/* SaigonBite OFDH: small progressive enhancements. Every page still works without JavaScript; the server checks every rule.
   Author: 523H0009 (Le Duy Hai Dang). */
(function () {
  "use strict";
  const $ = (s, el = document) => el.querySelector(s);
  const $$ = (s, el = document) => Array.from(el.querySelectorAll(s));
  const vnd = (n) => n.toLocaleString("en-US") + " VND";

  /* Toasts: success messages fade after a few seconds. */
  $$(".toast").forEach((t) => {
    const close = () => { t.classList.add("out"); setTimeout(() => t.remove(), 260); };
    $("button", t)?.addEventListener("click", close);
    setTimeout(close, 5500);
  });

  /* Confirm dialog for forms marked data-confirm (pause, archive, reject, report a failure). */
  const dlg = $("#confirm-dialog");
  $$("form[data-confirm]").forEach((f) => {
    f.addEventListener("submit", (e) => {
      if (f.dataset.confirmed === "1" || !dlg || typeof dlg.showModal !== "function") return;
      e.preventDefault();
      $("[data-title]", dlg).textContent = f.dataset.confirmTitle || "Are you sure?";
      $("[data-body]", dlg).textContent = f.dataset.confirm;
      $("[data-ok]", dlg).textContent = f.dataset.confirmOk || "Confirm";
      dlg.onclose = () => { if (dlg.returnValue === "ok") { f.dataset.confirmed = "1"; f.requestSubmit ? f.requestSubmit() : f.submit(); } };
      dlg.showModal();
    });
  });

  /* One click per action: stop double submits while the page reloads (the server is idempotent anyway). */
  $$("form[method=post]").forEach((f) => {
    f.addEventListener("submit", (e) => {
      if (e.defaultPrevented) return;
      setTimeout(() => $$("button[type=submit], button:not([type])", f).forEach((b) => { b.disabled = true; }), 0);
    });
  });

  /* Sign-in: a demo account only fills the real form; the password is still checked by the server. */
  $$("[data-fill-email]").forEach((b) => b.addEventListener("click", () => {
    const email = $("#signin-email"), pw = $("#signin-password");
    if (!email || !pw) return;
    email.value = b.dataset.fillEmail; pw.value = b.dataset.fillPassword || "";
    $$("[data-fill-email]").forEach((x) => x.classList.toggle("filled", x === b));
    $("#signin-form button[type=submit]")?.focus();
  }));

  /* Show or hide a password field. */
  $$("[data-pw-toggle]").forEach((b) => b.addEventListener("click", () => {
    const input = document.getElementById(b.dataset.pwToggle);
    const show = input.type === "password";
    input.type = show ? "text" : "password";
    b.textContent = show ? "Hide" : "Show";
    b.setAttribute("aria-label", show ? "Hide password" : "Show password");
  }));

  /* Registration: show the fields of the chosen customer type, and the hotel name only for a hotel address. */
  const typeRadios = $$("input[name=customerType]");
  if (typeRadios.length) {
    const syncType = () => {
      const t = $("input[name=customerType]:checked")?.value;
      $$("[data-for-type]").forEach((el) => { el.hidden = el.dataset.forType !== t; });
    };
    typeRadios.forEach((r) => r.addEventListener("change", syncType));
    syncType();
  }
  const addrType = $("select[name=addressType]");
  if (addrType) {
    const syncHotel = () => $$("[data-hotel-only]").forEach((el) => { el.hidden = addrType.value !== "Hotel"; });
    addrType.addEventListener("change", syncHotel);
    syncHotel();
  }

  /* Hub status filter and similar selects submit on change. */
  $$("select[data-autosubmit]").forEach((s) => s.addEventListener("change", () => s.form.submit()));

  /* ---------- Checkout menu: steppers, live cart, search and brand filter ---------- */
  const menu = $("#menu-form");
  if (menu) {
    const lines = $("#cart-lines"), empty = $("#cart-empty"), subtotal = $("#cart-subtotal"), count = $("#cart-count");
    const mCount = $("#m-count"), mTotal = $("#m-total");
    const dishes = $$(".dish", menu);
    const clamp = (v) => Math.max(0, Math.min(20, Number.isFinite(v) ? v : 0));
    const render = () => {
      let sum = 0, n = 0;
      lines.innerHTML = "";
      dishes.forEach((d) => {
        const input = $("input[type=number]", d);
        const q = clamp(parseInt(input.value, 10));
        if (String(q) !== input.value) input.value = q;
        d.classList.toggle("in-cart", q > 0);
        if (q > 0) {
          const price = Number(d.dataset.price);
          sum += q * price; n += q;
          const li = document.createElement("li");
          li.innerHTML = '<span class="q"></span><span class="n"></span><span class="p"></span>';
          li.children[0].textContent = q + "×";
          li.children[1].textContent = d.dataset.name;
          li.children[2].textContent = (q * price).toLocaleString("en-US");
          lines.appendChild(li);
        }
      });
      empty.hidden = n > 0;
      subtotal.textContent = vnd(sum);
      count.textContent = n === 1 ? "1 item" : n + " items";
      if (mCount) { mCount.textContent = n === 1 ? "1 item" : n + " items"; mTotal.textContent = vnd(sum); }
      document.body.classList.toggle("has-mobile-cart", n > 0);
      $(".mobile-cart")?.toggleAttribute("hidden", n === 0);
    };
    dishes.forEach((d) => {
      const input = $("input[type=number]", d);
      $$("button[data-step]", d).forEach((b) => b.addEventListener("click", () => {
        input.value = clamp(parseInt(input.value || "0", 10) + Number(b.dataset.step));
        render();
      }));
      input.addEventListener("input", render);
    });
    render();

    const search = $("#menu-search");
    const chips = $$("[data-brand-filter]");
    let brand = "all";
    const filter = () => {
      const q = (search?.value || "").trim().toLowerCase();
      dishes.forEach((d) => {
        const okBrand = brand === "all" || d.dataset.brand === brand;
        const okText = !q || d.dataset.search.includes(q);
        d.hidden = !(okBrand && okText);
      });
      $$(".brand-block", menu).forEach((b) => { b.hidden = $$(".dish:not([hidden])", b).length === 0; });
      const none = $("#menu-none");
      if (none) none.hidden = dishes.some((d) => !d.hidden);
    };
    search?.addEventListener("input", filter);
    chips.forEach((c) => c.addEventListener("click", () => {
      brand = c.dataset.brandFilter;
      chips.forEach((x) => { x.classList.toggle("on", x === c); x.setAttribute("aria-pressed", x === c); });
      filter();
    }));
  }

  /* ---------- Quote: the card or wallet number is asked for only when the method is online ---------- */
  const token = $(".token-field");
  if (token) {
    const sync = () => {
      const m = $("input[name=method]:checked");
      const online = m && m.value !== "Cash";
      token.hidden = !online;
      const label = $("[data-token-label]", token);
      if (label && m) label.textContent = m.value === "Card" ? "Card number" : "E-wallet number";
    };
    $$("input[name=method]").forEach((r) => r.addEventListener("change", sync));
    sync();
  }
})();
