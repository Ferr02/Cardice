// Internationalisation. English is the base language: the English text itself is the key.
//
// To add a language, create src/locales/<code>.js exporting an object that maps each English
// text to its translation (use {name}-style placeholders exactly as in the English text),
// then register it in `locales` below. Texts without a translation fall back to English.
const locales = {
  // ca: () => import('./locales/ca.js')  (example)
}

const LANG_KEY = 'cardice_lang'

let lang = 'en'
let messages = {}

// Loads the saved or browser language. Call once before the first render.
export async function initI18n() {
  const wanted = localStorage.getItem(LANG_KEY) || navigator.language.slice(0, 2)
  if (wanted !== 'en' && locales[wanted]) {
    messages = (await locales[wanted]()).default
    lang = wanted
  }
  document.documentElement.lang = lang
}

// t('Hello, {name}!', { name }) -> translated text with placeholders filled in.
// Values are inserted as they come: escape them first if the result goes into innerHTML.
export function t(text, vars) {
  const translated = messages[text] ?? text
  return vars
    ? translated.replace(/\{(\w+)\}/g, (match, key) => (key in vars ? vars[key] : match))
    : translated
}
