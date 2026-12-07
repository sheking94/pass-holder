import {
  assertKdfParamsAcceptable,
  deriveMasterKey,
  fromBase64,
  fromUtf8,
  newKdfParams,
  open,
  seal,
  toBase64,
  utf8,
  type KdfParams,
} from "@passholder/core";

/**
 * Unlocking with a PIN. The PIN never replaces the master password: it only re-wraps the keys this
 * browser already has after a normal unlock, so the vault can be opened again without typing the
 * master password. The phone knows nothing about the PIN.
 *
 * The PIN is 4-8 characters of any kind (digits only too) and is always kept on disk, so it works after a
 * browser restart (owner's decision, 2026-12-07). The attempt limit only stops someone who guesses through
 * the popup: someone with a copy of the PinLock (a copy of the Chrome profile) can try PINs offline without a
 * limit, and a 4-digit PIN falls in minutes. See docs/FUNKCJE.md, "PIN we wtyczce".
 */

export const PIN_MIN_LENGTH = 4;
export const PIN_MAX_LENGTH = 8;
/**
 * Older versions allowed long PINs of up to 64 characters. Such a PIN still opens its lock (accepted on
 * unlock), but a new PIN must be PIN_MIN_LENGTH-PIN_MAX_LENGTH characters.
 */
export const LEGACY_PIN_MAX_LENGTH = 64;

/** After this many wrong PINs in a row the PIN is deleted and only the master password works. */
export const MAX_PIN_ATTEMPTS = 5;

/** Shown wherever a new PIN of the wrong length is typed. */
export const INVALID_PIN = `PIN musi mieć od ${PIN_MIN_LENGTH} do ${PIN_MAX_LENGTH} znaków`;

const PIN_LOCK_AAD = "passholder/v1/pin-lock";

/** Kept in chrome.storage.local (older versions could keep it in session storage, see PinStore). */
export interface PinLock {
  /** Own Argon2id salt and parameters, unrelated to the master password ones. */
  kdf: KdfParams;
  /** AES-256-GCM of JSON {vaultKey} under the key derived from the PIN. */
  wrappedKeys: string;
  /** Wrong PINs since the last successful unlock (by PIN or by master password). */
  failedAttempts: number;
}

/** What the extension needs while unlocked: the vault key (the P2P static key is sealed under it in the account). */
export interface UnlockKeys {
  vaultKey: Uint8Array;
}

export class WrongPinError extends Error {}

/** A new PIN: 4-8 characters of any kind. */
export function isValidPin(pin: string): boolean {
  return pin.length >= PIN_MIN_LENGTH && pin.length <= PIN_MAX_LENGTH;
}

/** What unlock accepts: a new PIN or a long one set by an older version (up to LEGACY_PIN_MAX_LENGTH). */
export function isAcceptedPin(pin: string): boolean {
  return pin.length >= PIN_MIN_LENGTH && pin.length <= LEGACY_PIN_MAX_LENGTH;
}

export async function createPinLock(pin: string, keys: UnlockKeys): Promise<PinLock> {
  if (!isValidPin(pin)) throw new Error(INVALID_PIN);
  const kdf = newKdfParams();
  const pinKey = await deriveMasterKey(pin, kdf);
  const plaintext = utf8(JSON.stringify({ vaultKey: toBase64(keys.vaultKey) }));
  return { kdf, wrappedKeys: await seal(pinKey, plaintext, PIN_LOCK_AAD), failedAttempts: 0 };
}

/** Throws WrongPinError if the PIN is wrong (the GCM tag does not verify). */
export async function openPinLock(pin: string, lock: PinLock): Promise<UnlockKeys> {
  if (!isAcceptedPin(pin)) throw new WrongPinError(INVALID_PIN);
  // Security review V3-I5: the lock is read from storage, so its KDF gets the same bounds as one from the phone.
  assertKdfParamsAcceptable(lock.kdf);
  const pinKey = await deriveMasterKey(pin, lock.kdf);
  let plaintext: Uint8Array;
  try {
    plaintext = await open(pinKey, lock.wrappedKeys, PIN_LOCK_AAD);
  } catch {
    throw new WrongPinError("Zły PIN");
  }
  const parsed = JSON.parse(fromUtf8(plaintext)) as { vaultKey: string };
  return { vaultKey: fromBase64(parsed.vaultKey) };
}
