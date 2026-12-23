// WellBe GitHub Pages yapılandırması — yayınlarken kendi GitHub kullanıcı adınız ve iletişim adresinizle güncelleyin.
window.WELLBE_CONFIG = {
  githubRepo: "mskus/WellBe",
  latestVersion: "v0.6.0",
  playStoreUrl: "https://play.google.com/store/apps/details?id=com.wellbe.app",
  contactEmail: "msafakkus@gmail.com",
};

(function () {
  const root = document.documentElement;
  const savedTheme = localStorage.getItem("wellbe-site-theme");
  if (savedTheme === "light" || savedTheme === "dark") {
    root.setAttribute("data-theme", savedTheme);
  }

  // Tema değiştirici
  const themeBtn = document.querySelector("[data-theme-toggle]");
  if (themeBtn) {
    themeBtn.addEventListener("click", () => {
      const next = root.getAttribute("data-theme") === "light" ? "dark" : "light";
      root.setAttribute("data-theme", next);
      localStorage.setItem("wellbe-site-theme", next);
      themeBtn.setAttribute("aria-label", next === "light" ? "Koyu temaya geç" : "Açık temaya geç");
    });
  }

  // Mobil menü
  const menuBtn = document.querySelector("[data-menu-toggle]");
  const navLinks = document.querySelector("[data-nav-links]");
  if (menuBtn && navLinks) {
    menuBtn.addEventListener("click", () => {
      const open = navLinks.classList.toggle("is-open");
      menuBtn.setAttribute("aria-expanded", String(open));
    });
    navLinks.querySelectorAll("a").forEach((link) => {
      link.addEventListener("click", () => {
        navLinks.classList.remove("is-open");
        menuBtn.setAttribute("aria-expanded", "false");
      });
    });
    document.addEventListener("keydown", (e) => {
      if (e.key === "Escape" && navLinks.classList.contains("is-open")) {
        navLinks.classList.remove("is-open");
        menuBtn.setAttribute("aria-expanded", "false");
        menuBtn.focus();
      }
    });
  }

  // Önizleme sekmeleri
  const tabButtons = document.querySelectorAll("[data-preview-tab]");
  const panels = document.querySelectorAll("[data-preview-panel]");
  tabButtons.forEach((btn) => {
    btn.addEventListener("click", () => {
      const target = btn.getAttribute("data-preview-tab");
      tabButtons.forEach((b) => b.setAttribute("aria-selected", String(b === btn)));
      panels.forEach((p) => p.classList.toggle("is-active", p.getAttribute("data-preview-panel") === target));
    });
  });

  // SSS akordeon
  document.querySelectorAll("[data-faq-btn]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const item = btn.closest(".faq-item");
      if (!item) return;
      const isOpen = item.getAttribute("data-open") === "true";
      item.setAttribute("data-open", String(!isOpen));
      btn.setAttribute("aria-expanded", String(!isOpen));
    });
  });

  // Görsel büyütme (Lightbox)
  const lightbox = document.querySelector("[data-lightbox]");
  const lightboxImg = document.querySelector("[data-lightbox-img]");
  const lightboxCaption = document.querySelector("[data-lightbox-caption]");
  const lightboxClose = document.querySelector("[data-lightbox-close]");
  if (lightbox && lightboxImg) {
    const closeLightbox = () => {
      lightbox.classList.remove("is-open");
      lightbox.setAttribute("aria-hidden", "true");
    };
    document.querySelectorAll("[data-zoom-src]").forEach((trigger) => {
      trigger.addEventListener("click", () => {
        lightboxImg.setAttribute("src", trigger.getAttribute("data-zoom-src") || "");
        lightboxImg.setAttribute("alt", trigger.getAttribute("data-zoom-alt") || "");
        if (lightboxCaption) {
          lightboxCaption.textContent = trigger.getAttribute("data-zoom-alt") || "";
        }
        lightbox.classList.add("is-open");
        lightbox.setAttribute("aria-hidden", "false");
        if (lightboxClose) lightboxClose.focus();
      });
    });
    if (lightboxClose) lightboxClose.addEventListener("click", closeLightbox);
    lightbox.addEventListener("click", (e) => {
      if (e.target === lightbox) closeLightbox();
    });
    document.addEventListener("keydown", (e) => {
      if (e.key === "Escape" && lightbox.classList.contains("is-open")) closeLightbox();
    });
  }

  // Dinamik GitHub & iletişim bağlantıları
  const cfg = window.WELLBE_CONFIG;
  const releasesBase = `https://github.com/${cfg.githubRepo}/releases/latest`;
  document.querySelectorAll("[data-github-releases]").forEach((el) => {
    el.setAttribute("href", releasesBase);
  });
  document.querySelectorAll("[data-github-repo]").forEach((el) => {
    el.setAttribute("href", `https://github.com/${cfg.githubRepo}`);
  });
  document.querySelectorAll("[data-play-store]").forEach((el) => {
    el.setAttribute("href", cfg.playStoreUrl);
  });
  document.querySelectorAll("[data-contact-email]").forEach((el) => {
    el.setAttribute("href", `mailto:${cfg.contactEmail}`);
    if (!el.textContent.trim()) el.textContent = cfg.contactEmail;
  });
})();
