import { describe, expect, it } from "vitest";
import { deriveMasterKey, newKdfParams, seal, utf8 } from "@passholder/core";
import { INVALID_PIN, MAX_PIN_ATTEMPTS, openPinLock, type PinLock } from "../src/pin-lock.ts";
import { memoryStore, STORAGE_KEYS, VaultStore } from "../src/vault-store.ts";
import { pairedBrowser, PASSWORD, newLogin } from "./fake-phone.ts";

const PIN = "4821";

/** A browser with a vault and one entry, locked, with the PIN on. */
async function lockedBrowserWithPin(pin = PIN) {
  const { local, session, store, makeClient } = await pairedBrowser();
  await store.putEntry("1", newLogin({ name: "bank.pl", username: "jan", password: "s3cret" }));
  await store.enablePin(pin);
  await store.lock();
  return { local, session, store, makeClient };
}

const names = (store: VaultStore) => store.listEntries("login").map((e) => e.data.name);

describe("Unlocking with a PIN", () => {
  it("unlocks with the PIN, and the keys it restores can still sync", async () => {
    const { store } = await lockedBrowserWithPin();
    expect(store.isUnlocked()).toBe(false);
    expect(await store.pinStatus()).toEqual({ attemptsLeft: MAX_PIN_ATTEMPTS });

    await store.unlockWithPin(PIN);
    expect(names(store)).toEqual(["bank.pl"]);
    await store.sync(); // the static key is unsealed with the vault key that came out of the PIN lock
    expect(store.pendingCount()).toBe(0);
  }, 60_000);

  it("counts wrong PINs and deletes the PIN after the last attempt", async () => {
    const { store } = await lockedBrowserWithPin();
    for (let left = MAX_PIN_ATTEMPTS - 1; left > 0; left--) {
      await expect(store.unlockWithPin("0000")).rejects.toThrow(`Pozostało prób: ${left}`);
      expect((await store.pinStatus())?.attemptsLeft).toBe(left);
    }
    await expect(store.unlockWithPin("0000")).rejects.toThrow("ostatnia próba");
    expect(await store.pinStatus()).toBeUndefined();
    await expect(store.unlockWithPin(PIN)).rejects.toThrow("PIN jest wyłączony");

    await store.unlock(PASSWORD); // the master password always works
    expect(names(store)).toEqual(["bank.pl"]);
  }, 120_000);

  it("resets the counter after a correct PIN or the master password", async () => {
    const { store } = await lockedBrowserWithPin();
    await expect(store.unlockWithPin("1111")).rejects.toThrow();
    await store.unlockWithPin(PIN);
    expect((await store.pinStatus())?.attemptsLeft).toBe(MAX_PIN_ATTEMPTS);

    await store.lock();
    await expect(store.unlockWithPin("1111")).rejects.toThrow();
    await store.unlock(PASSWORD);
    expect((await store.pinStatus())?.attemptsLeft).toBe(MAX_PIN_ATTEMPTS);
  }, 60_000);

  it("counts parallel wrong PINs from several popup tabs one by one (V3-N4)", async () => {
    const { local, session, store } = await lockedBrowserWithPin();
    const tabs = [store, new VaultStore({ local, session }), new VaultStore({ local, session })];
    const results = await Promise.allSettled(tabs.map((tab) => tab.unlockWithPin("0000")));
    expect(results.every((r) => r.status === "rejected")).toBe(true);
    expect((await store.pinStatus())?.attemptsLeft).toBe(MAX_PIN_ATTEMPTS - 3);
  }, 60_000);

  it("refuses a PIN lock whose KDF read from storage is out of bounds (V3-I5)", async () => {
    const { local, store } = await lockedBrowserWithPin();
    const lock = (await local.get<PinLock>(STORAGE_KEYS.pinLock))!;
    await local.set(STORAGE_KEYS.pinLock, { ...lock, kdf: { ...lock.kdf, memoryKiB: 8 } });
    await expect(store.unlockWithPin(PIN)).rejects.toThrow("KDF memory out of range");
    expect(store.isUnlocked()).toBe(false);
  }, 60_000);

  it("accepts a new PIN of 4-8 characters of any kind, digits only too", async () => {
    const { store, local } = await lockedBrowserWithPin();
    await store.unlock(PASSWORD);
    for (const bad of ["", "abc", "123", "123456789", "kot-psa-1"]) {
      await expect(store.enablePin(bad)).rejects.toThrow(INVALID_PIN);
    }
    for (const good of ["1234", "12345678", "kot!", "Ab 1-ż@#"]) {
      await store.enablePin(good);
      await store.lock();
      await store.unlockWithPin(good);
      expect(names(store)).toEqual(["bank.pl"]);
    }
    expect(await local.get(STORAGE_KEYS.pinLock)).toBeDefined();
  }, 120_000);

  it("does not count input of the wrong length", async () => {
    const { store } = await lockedBrowserWithPin();
    for (const bad of ["", "123", "x".repeat(65)]) {
      await expect(store.unlockWithPin(bad)).rejects.toThrow(INVALID_PIN);
    }
    expect((await store.pinStatus())?.attemptsLeft).toBe(MAX_PIN_ATTEMPTS);
  }, 60_000);

  it("keeps the PIN on disk only, so it works after a browser restart", async () => {
    const { local, session, makeClient } = await lockedBrowserWithPin();
    expect(await session.get(STORAGE_KEYS.pinLock)).toBeUndefined();
    const restarted = new VaultStore({ local, session: memoryStore(), makeClient }); // session storage is empty after a restart
    expect(await restarted.pinStatus()).toEqual({ attemptsLeft: MAX_PIN_ATTEMPTS });
    await restarted.unlockWithPin(PIN);
    expect(names(restarted)).toEqual(["bank.pl"]);
  }, 60_000);

  it("keeps only encrypted keys in the PIN lock and removes it on disable and disconnect", async () => {
    const { store, local } = await lockedBrowserWithPin();
    await store.unlock(PASSWORD);
    const lock = await local.get<PinLock>(STORAGE_KEYS.pinLock);
    expect(Object.keys(lock!).sort()).toEqual(["failedAttempts", "kdf", "wrappedKeys"]);
    // Only the vault key is wrapped; the P2P static key is sealed under it in the account.
    expect(Object.keys(await openPinLock(PIN, lock!))).toEqual(["vaultKey"]);
    expect(lock!.kdf.salt).not.toBe((await store.getAccount())!.kdf.salt);

    await store.disablePin();
    expect(await store.pinStatus()).toBeUndefined();

    await store.enablePin("6543");
    await store.disconnect({ force: true }); // the vault has an unsynced entry; the user confirmed
    expect(await local.get(STORAGE_KEYS.pinLock)).toBeUndefined();
  }, 60_000);

  /**
   * A lock as an older version saved it, in session storage (the default then) or on disk. Built by hand
   * because createPinLock refuses the long PINs older versions allowed.
   */
  async function withOldLock(pin: string, inSession: boolean) {
    const browser = await lockedBrowserWithPin();
    const { store, local, session } = browser;
    await store.unlock(PASSWORD);
    const { vaultKey } = (await session.get<{ vaultKey: string }>(STORAGE_KEYS.sessionKeys))!;
    await store.disablePin();
    const kdf = newKdfParams();
    const plaintext = utf8(JSON.stringify({ vaultKey }));
    const wrappedKeys = await seal(
      await deriveMasterKey(pin, kdf),
      plaintext,
      "passholder/v1/pin-lock",
    );
    const lock: PinLock = { kdf, wrappedKeys, failedAttempts: 0 };
    await (inSession ? session : local).set(STORAGE_KEYS.pinLock, lock);
    await store.lock();
    return browser;
  }

  it("moves a PIN an older version kept in session storage to disk (migration)", async () => {
    const { store, local, session, makeClient } = await withOldLock("1234", true);
    expect(await store.pinStatus()).toEqual({ attemptsLeft: MAX_PIN_ATTEMPTS });
    expect(await session.get(STORAGE_KEYS.pinLock)).toBeUndefined();
    expect(await local.get(STORAGE_KEYS.pinLock)).toBeDefined();
    const restarted = new VaultStore({ local, session: memoryStore(), makeClient });
    await restarted.unlockWithPin("1234");
    expect(names(restarted)).toEqual(["bank.pl"]);
  }, 60_000);

  it("still opens a long PIN set by an older version, on disk or in memory", async () => {
    const longPin = "kot-4821-psa-dlugi";
    for (const inSession of [false, true]) {
      const { store, local, session } = await withOldLock(longPin, inSession);
      await store.unlockWithPin(longPin);
      expect(names(store)).toEqual(["bank.pl"]);
      expect(await session.get(STORAGE_KEYS.pinLock)).toBeUndefined();
      expect((await local.get<PinLock>(STORAGE_KEYS.pinLock))?.failedAttempts).toBe(0);
    }
  }, 120_000);

  it("needs an unlocked vault to turn the PIN on", async () => {
    const { store } = await lockedBrowserWithPin();
    await expect(store.enablePin("9999")).rejects.toThrow("zablokowany");
  }, 60_000);
});
