import {
  INVALID_PIN,
  isValidPin,
  MAX_PIN_ATTEMPTS,
  PIN_MAX_LENGTH,
  PIN_MIN_LENGTH,
} from "../pin-lock.ts";
import { busy, form, h, passwordField, pinInput, setStatus, show, statusLine } from "../ui/dom.ts";
import { store } from "../ui/state.ts";
import { backToListButton, views } from "./router.ts";

/** "PIN" on the list: how the PIN is set up now, or the form that turns it on. */
export async function pinSettingsView() {
  const current = await store.pinStatus();
  if (current) pinEnabledView();
  else pinSetupView();
}

function pinEnabledView() {
  show(
    h("h1", {}, "Logowanie PIN-em"),
    h("p", {}, "PIN jest włączony. Działa też po ponownym uruchomieniu przeglądarki."),
    h(
      "div",
      { class: "actions" },
      h(
        "button",
        {
          class: "danger",
          onclick: async () => {
            await store.disablePin();
            views().list({
              message: "PIN wyłączony. Do odblokowania potrzebne będzie hasło główne.",
            });
          },
        },
        "Wyłącz PIN",
      ),
      backToListButton(),
    ),
    statusLine(),
  );
}

function pinSetupView() {
  const pin = pinInput({ autocomplete: "new-password" });
  const repeat = pinInput({ autocomplete: "new-password" });
  const status = statusLine();
  const submit = () => {
    if (!isValidPin(pin.value)) return setStatus(status, INVALID_PIN, true);
    if (pin.value !== repeat.value) return setStatus(status, "PIN-y się różnią", true);
    void busy(status, "Liczę klucz z PIN-u…", async () => {
      await store.enablePin(pin.value);
      views().list({ message: "PIN włączony. Użyjesz go po zablokowaniu sejfu." });
    });
  };

  show(
    h("h1", {}, "Włącz logowanie PIN-em"),
    h(
      "p",
      { class: "hint" },
      `PIN odblokowuje sejf tylko w tej przeglądarce. Hasło główne dalej działa. Po ${MAX_PIN_ATTEMPTS} błędnych PIN-ach z rzędu PIN zostanie wyłączony.`,
    ),
    form(
      submit,
      h(
        "label",
        {},
        `PIN (${PIN_MIN_LENGTH}-${PIN_MAX_LENGTH} dowolnych znaków, mogą być same cyfry)`,
      ),
      passwordField(pin).row,
      h("label", {}, "Powtórz PIN"),
      passwordField(repeat).row,
      h(
        "p",
        { class: "hint" },
        "PIN jest zapisany na dysku i działa też po ponownym uruchomieniu przeglądarki. Ktoś z kopią profilu Chrome mógłby zgadywać go bez limitu prób (krótki PIN z samych cyfr w kilka minut), dlatego dłuższy PIN z literami chroni lepiej. Zalecane szyfrowanie dysku (BitLocker).",
      ),
      h(
        "div",
        { class: "actions" },
        h("button", { type: "submit", class: "primary" }, "Włącz PIN"),
        backToListButton(),
      ),
    ),
    status,
  );
  pin.focus();
}
