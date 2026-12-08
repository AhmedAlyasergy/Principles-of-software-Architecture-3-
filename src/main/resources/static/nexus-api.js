// Nexus web pages: shared security helper (ADR-004).
// Loaded before each page's own script. It wraps fetch() so that:
//  1. every POST/PUT/DELETE sends the CSRF token (XSRF-TOKEN cookie -> X-XSRF-TOKEN header),
//  2. a 401 answer (not logged in / session expired) sends the user back to the login page.
(function () {
  const originalFetch = window.fetch.bind(window);
  const SAFE_METHODS = ["GET", "HEAD", "OPTIONS", "TRACE"];

  function readCookie(name) {
    const match = document.cookie
      .split("; ")
      .find((row) => row.startsWith(name + "="));
    return match ? decodeURIComponent(match.split("=")[1]) : null;
  }

  window.fetch = async function (input, init) {
    const options = Object.assign({ credentials: "same-origin" }, init || {});
    const method = (options.method || "GET").toUpperCase();

    if (!SAFE_METHODS.includes(method)) {
      const headers = new Headers(options.headers || {});
      const token = readCookie("XSRF-TOKEN");
      if (token && !headers.has("X-XSRF-TOKEN")) {
        headers.set("X-XSRF-TOKEN", token);
      }
      options.headers = headers;
    }

    const response = await originalFetch(input, options);
    const onLoginPage = window.location.pathname.endsWith("login.html");
    if (response.status === 401 && !onLoginPage) {
      window.location.href = "login.html";
    }
    return response;
  };

  window.nexusLogout = async function () {
    try {
      await window.fetch("/api/auth/logout", { method: "POST" });
    } finally {
      window.location.href = "login.html";
    }
  };
})();
