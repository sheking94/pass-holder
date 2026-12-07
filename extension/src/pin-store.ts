import {
  createPinLock,
  INVALID_PIN,
  isAcceptedPin,
  isValidPin,
  MAX_PIN_ATTEMPTS,
  openPinLock,
  WrongPinError,
  type PinLock,
  type UnlockKeys,
} from "./pin-lock.ts";
import { STORAGE_KEYS, type KeyValueStore } from "./storage.ts";

/** Whether unlocking with a PIN is on: the PIN always works after a browser restart. */
export interface PinStatus {
  attemptsLeft: number;
}

/** Runs work alone among every caller that uses the same lock name, then releases it. */
export type ExclusiveRunner = <T>(work: () => Promise<T>) => Promise<T>;

const PIN_LOCK_NAME = "passholder-pin";
let localQueue: Promise<unknown> = Promise.resolve();

/**
 * Security review V3-N4: every popup tab and the service worker share the extension's origin, so the Web Locks
 * API (navigator.locks) makes PIN attempts from all of them run one at a time. Where it is missing (tests in
 * Node) one queue per JavaScript context does the same within it.
 */
export const pinAttemptLock: ExclusiveRunner = (work) => {
  const locks = (globalThis.navigator as Navigator | undefined)?.locks;
  if (locks) return locks.request(PIN_LOCK_NAME, work);
  const run = localQueue.then(work, work);
  localQueue = run.catch(() => undefined);
  return run;
};

/**
 * Where the PinLock is kept and how wrong attempts are counted. pin-lock.ts does the cryptography;
 * this class keeps the lock in local storage (on disk, so it survives a browser restart) and keeps
 * failedAttempts up to date. A lock an older version kept in session storage is moved to local storage
 * the first time it is looked up (find): the lock is already encrypted, so that needs no PIN.
 * VaultStore uses it for unlockWithPin, enablePin, disablePin and pinStatus.
 */
export class PinStore {
  constructor(
    private readonly local: KeyValueStore,
    private readonly session: KeyValueStore,
    private readonly exclusive: ExclusiveRunner = pinAttemptLock,
  ) {}

  /** undefined when the PIN is off. */
  async status(): Promise<PinStatus | undefined> {
    const found = await this.find();
    if (!found) return undefined;
    return {
      attemptsLeft: Math.max(0, MAX_PIN_ATTEMPTS - found.failedAttempts),
    };
  }

  /**
   * Wraps keys under the PIN and keeps the lock in local storage (on disk), so it works after a browser
   * restart. A copy of it can be guessed offline without the attempt limit: see pin-lock.ts.
   */
  async enable(pin: string, keys: UnlockKeys): Promise<void> {
    if (!isValidPin(pin)) throw new Error(INVALID_PIN);
    const lock = await createPinLock(pin, keys);
    await this.disable();
    await this.local.set(STORAGE_KEYS.pinLock, lock);
  }

  /** Also removes a lock an older version kept in session storage. */
  async disable(): Promise<void> {
    await this.session.remove(STORAGE_KEYS.pinLock);
    await this.local.remove(STORAGE_KEYS.pinLock);
  }

  /**
   * The keys wrapped under this PIN. Every wrong PIN counts; after MAX_PIN_ATTEMPTS in a row the PIN is
   * deleted and only the master password works. A PIN of the wrong length is refused without counting
   * (isAcceptedPin: a long PIN from an older version still opens its lock).
   * Attempts run one at a time (pinAttemptLock): read and write of failedAttempts are not atomic, so parallel
   * attempts from several popup tabs would otherwise count as one (security review V3-N4).
   */
  async unlock(pin: string): Promise<UnlockKeys> {
    if (!isAcceptedPin(pin)) throw new Error(INVALID_PIN);
    return this.exclusive(() => this.attempt(pin));
  }

  private async attempt(pin: string): Promise<UnlockKeys> {
    const lock = await this.find();
    if (!lock) throw new Error("PIN jest wyłączony. Odblokuj hasłem głównym.");
    const attempts = lock.failedAttempts + 1;
    // Counted before checking, so closing the popup during the slow Argon2id does not give a free guess.
    await this.local.set(STORAGE_KEYS.pinLock, {
      ...lock,
      failedAttempts: attempts,
    } satisfies PinLock);
    let keys: UnlockKeys;
    try {
      keys = await openPinLock(pin, lock);
    } catch (error) {
      if (!(error instanceof WrongPinError)) throw error;
      if (attempts >= MAX_PIN_ATTEMPTS) {
        await this.disable();
        throw new Error(
          "Zły PIN. To była ostatnia próba: PIN został wyłączony, odblokuj hasłem głównym.",
          { cause: error },
        );
      }
      throw new Error(`Zły PIN. Pozostało prób: ${MAX_PIN_ATTEMPTS - attempts}.`, {
        cause: error,
      });
    }
    await this.local.set(STORAGE_KEYS.pinLock, { ...lock, failedAttempts: 0 } satisfies PinLock);
    return keys;
  }

  /** After an unlock with the master password the count of wrong PINs starts again. */
  async resetAttempts(): Promise<void> {
    const lock = await this.find();
    if (lock && lock.failedAttempts > 0) {
      await this.local.set(STORAGE_KEYS.pinLock, { ...lock, failedAttempts: 0 } satisfies PinLock);
    }
  }

  /**
   * The lock, from local storage. Older versions kept the PIN in session storage unless "remember after
   * restart" was ticked: such a lock is moved to local storage here, so from now on it survives a restart.
   */
  private async find(): Promise<PinLock | undefined> {
    const fromSession = await this.session.get<PinLock>(STORAGE_KEYS.pinLock);
    if (fromSession) {
      await this.local.set(STORAGE_KEYS.pinLock, fromSession);
      await this.session.remove(STORAGE_KEYS.pinLock);
      return fromSession;
    }
    return this.local.get<PinLock>(STORAGE_KEYS.pinLock);
  }
}
