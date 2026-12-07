/* SaigonBite OFDH: progressive enhancements. Every page works without JavaScript; the server enforces every rule.
   Author: 523H0009 (Le Duy Hai Dang). */
(function () {
  "use strict";
  const $ = (s, el = document) => el.querySelector(s);
  const $$ = (s, el = document) => Array.from(el.querySelectorAll(s));
  const vnd = (n) => n.toLocaleString("en-US") + " VND";
  const CART_KEY = "saigonbite_cart_v1";

  /* Clear saved cart once an order is confirmed. */
  if ($("[data-clear-cart='1']")) {
    try { localStorage.removeItem(CART_KEY); } catch (_) {}
  }

  /* Toasts: success messages fade after a few seconds. */
  $$(".toast").forEach((t) => {
    const close = () => { t.classList.add("out"); setTimeout(() => t.remove(), 260); };
    $("button", t)?.addEventListener("click", close);
    setTimeout(close, 5500);
  });

  /* Confirm dialog for forms marked data-confirm (pause, archive, reject, cancel, report a failure). */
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

  /* Show or hide a password field. */
  $$("[data-pw-toggle]").forEach((b) => b.addEventListener("click", () => {
    const input = document.getElementById(b.dataset.pwToggle);
    if (!input) return;
    const show = input.type === "password";
    input.type = show ? "text" : "password";
    b.textContent = show ? "Hide" : "Show";
    b.setAttribute("aria-label", show ? "Hide password" : "Show password");
  }));

  /* Registration & account forms: toggle fields by customer type / address type. */
  const typeRadios = $$("input[name=customerType]");
  if (typeRadios.length) {
    const syncType = () => {
      const t = $("input[name=customerType]:checked")?.value;
      $$("[data-for-type]").forEach((el) => { el.hidden = el.dataset.forType !== t; });
    };
    typeRadios.forEach((r) => r.addEventListener("change", syncType));
    syncType();
  }
  $$("select[name=addressType]").forEach((addrType) => {
    const scope = addrType.closest("form") || document;
    const syncHotel = () => $$("[data-hotel-only]", scope).forEach((el) => { el.hidden = addrType.value !== "Hotel"; });
    addrType.addEventListener("change", syncHotel);
    syncHotel();
  });

  /* Hub status filter and similar selects submit on change. */
  $$("select[data-autosubmit]").forEach((s) => s.addEventListener("change", () => s.form.submit()));

  /* ---------- Storefront & Checkout menu: persistent cart, steppers, search, brand & tag filters ---------- */
  const menu = $("#menu-form");
  if (menu) {
    const scope = menu.closest("[data-cart-scope]") || menu;
    const lines = $("#cart-lines"), empty = $("#cart-empty"), subtotal = $("#cart-subtotal"), count = $("#cart-count");
    const mCount = $("#m-count"), mTotal = $("#m-total");
    const voucherInput = $("#cart-voucher") || $("input[name=voucherCode]", scope);
    const dishes = $$(".dish", menu);
    const clamp = (v) => Math.max(0, Math.min(20, Number.isFinite(v) ? v : 0));

    const loadCart = () => {
      try { return JSON.parse(localStorage.getItem(CART_KEY) || "null") || { items: {}, voucher: "" }; }
      catch (_) { return { items: {}, voucher: "" }; }
    };
    const saveCart = (items, voucher) => {
      try { localStorage.setItem(CART_KEY, JSON.stringify({ hubId: menu.dataset.hubId || "", items, voucher: voucher || "" })); }
      catch (_) {}
    };

    /* Hydrate from localStorage so items added on / carry into /customer/order seamlessly. */
    const stored = loadCart();
    if (stored && stored.items) {
      dishes.forEach((d) => {
        const id = d.dataset.itemId;
        const input = $("input[type=number]", d);
        if (id && stored.items[id] && parseInt(input.value || "0", 10) === 0) {
          input.value = clamp(parseInt(stored.items[id], 10));
        }
      });
    }
    if (voucherInput && !voucherInput.value && stored.voucher) {
      voucherInput.value = stored.voucher;
    }

    const render = () => {
      let sum = 0, n = 0;
      const itemsMap = {};
      lines.innerHTML = "";
      dishes.forEach((d) => {
        const input = $("input[type=number]", d);
        const q = clamp(parseInt(input.value, 10));
        if (String(q) !== input.value) input.value = q;
        d.classList.toggle("in-cart", q > 0);
        if (q > 0) {
          if (d.dataset.itemId) itemsMap[d.dataset.itemId] = q;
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
      saveCart(itemsMap, voucherInput ? voucherInput.value.trim().toUpperCase() : "");
    };

    dishes.forEach((d) => {
      const input = $("input[type=number]", d);
      $$("button[data-step]", d).forEach((b) => b.addEventListener("click", () => {
        input.value = clamp(parseInt(input.value || "0", 10) + Number(b.dataset.step));
        render();
      }));
      input.addEventListener("input", render);
    });
    voucherInput?.addEventListener("input", () => {
      const cur = loadCart();
      saveCart(cur.items || {}, voucherInput.value.trim().toUpperCase());
    });
    $$("[data-apply-voucher]").forEach((btn) => btn.addEventListener("click", () => {
      const code = btn.dataset.applyVoucher;
      if (voucherInput) {
        voucherInput.value = code;
        voucherInput.dispatchEvent(new Event("input", { bubbles: true }));
      }
      $$("[data-apply-voucher]").forEach((x) => {
        const on = x.dataset.applyVoucher === code;
        x.classList.toggle("applied", on);
        const cta = $(".v-cta", x);
        if (cta) cta.textContent = on ? "Applied ✓" : "Apply";
      });
    }));
    render();

    const search = $("#menu-search");
    const brandChips = $$("[data-brand-filter]");
    const tagChips = $$("[data-tag-filter]");
    let brand = "all", tag = "all";
    const filter = () => {
      const q = (search?.value || "").trim().toLowerCase();
      dishes.forEach((d) => {
        const okBrand = brand === "all" || d.dataset.brand === brand;
        const okTag = tag === "all" || (d.dataset.tag || "") === tag;
        const okText = !q || (d.dataset.search || "").includes(q);
        d.hidden = !(okBrand && okTag && okText);
      });
      $$(".brand-block", menu).forEach((b) => { b.hidden = $$(".dish:not([hidden])", b).length === 0; });
      const none = $("#menu-none");
      if (none) none.hidden = dishes.some((d) => !d.hidden);
    };
    search?.addEventListener("input", filter);
    brandChips.forEach((c) => c.addEventListener("click", () => {
      brand = c.dataset.brandFilter;
      brandChips.forEach((x) => { x.classList.toggle("on", x === c); x.setAttribute("aria-pressed", x === c); });
      filter();
    }));
    tagChips.forEach((c) => c.addEventListener("click", () => {
      tag = c.dataset.tagFilter;
      tagChips.forEach((x) => { x.classList.toggle("on", x === c); x.setAttribute("aria-pressed", x === c); });
      filter();
    }));
  }

  /* ---------- Quote: payment method details (card/wallet) ---------- */
  const token = $(".token-field");
  if (token) {
    const tokenInput = $("#pay-token");
    const sync = () => {
      const m = $("input[name=method]:checked");
      const online = m && m.value !== "Cash";
      token.hidden = !online;
      const label = $("[data-token-label]", token);
      if (label && m) {
        label.textContent = m.value === "Card" ? "Card number" : "E-wallet mobile / account";
      }
      if (tokenInput && m) {
        tokenInput.placeholder = m.value === "Card" ? "4242 4242 4242 4242" : "0901 234 567";
      }
      $$("[data-pay-extra]").forEach((el) => { el.hidden = !m || el.dataset.payExtra !== m.value; });
    };
    $$("input[name=method]").forEach((r) => r.addEventListener("change", sync));
    $$("[data-wallet-chip]").forEach((btn) => btn.addEventListener("click", () => {
      $$("[data-wallet-chip]").forEach((x) => x.classList.toggle("on", x === btn));
    }));
    sync();
  }

  /* ---------- Live 5-second polling for Customer order tracker, Kitchen KDS, and Shipper ready list ---------- */
  const isBusyTyping = () => {
    const a = document.activeElement;
    if (a && (a.tagName === "INPUT" || a.tagName === "TEXTAREA" || a.tagName === "SELECT")) return true;
    return !!$("details[open]");
  };

  const liveOrderEl = $("[data-live-order]");
  if (liveOrderEl && liveOrderEl.dataset.liveOrder) {
    const orderId = liveOrderEl.dataset.liveOrder;
    const currentState = liveOrderEl.dataset.liveState;
    setInterval(async () => {
      if (document.hidden || isBusyTyping()) return;
      try {
        const res = await fetch("/api/customer/orders/" + orderId + "/status", { headers: { Accept: "application/json" } });
        if (!res.ok) return;
        const data = await res.json();
        if (data.state && data.state !== currentState) location.reload();
      } catch (_) {}
    }, 5000);
  }

  if ($("[data-live-kitchen]")) {
    let sig = null;
    const poll = async () => {
      if (document.hidden || isBusyTyping()) return;
      try {
        const res = await fetch("/api/kitchen/queue/summary", { headers: { Accept: "application/json" } });
        if (!res.ok) return;
        const data = await res.json();
        if (sig === null) sig = data.signature;
        else if (data.signature !== sig) location.reload();
      } catch (_) {}
    };
    poll();
    setInterval(poll, 5000);
  }

  if ($("[data-live-shipper]")) {
    let sig = null;
    const poll = async () => {
      if (document.hidden || isBusyTyping()) return;
      try {
        const res = await fetch("/api/shipper/ready/summary", { headers: { Accept: "application/json" } });
        if (!res.ok) return;
        const data = await res.json();
        if (sig === null) sig = data.signature;
        else if (data.signature !== sig) location.reload();
      } catch (_) {}
    };
    poll();
    setInterval(poll, 5000);
  }
})();
