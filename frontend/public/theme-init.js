/* Aplicación temprana: conservar la clave y normalización de ThemeService. */
(function () {
  'use strict';
  var theme = 'dark';
  try {
    var saved = window.localStorage.getItem('conciliayc.theme');
    if (saved === 'light' || saved === 'dark') theme = saved;
    else if (saved !== null) window.localStorage.setItem('conciliayc.theme', 'dark');
  } catch (_) { /* Storage puede estar bloqueado; mantener el tema seguro. */ }
  document.documentElement.setAttribute('data-theme', theme);
  document.documentElement.style.colorScheme = theme;
})();
