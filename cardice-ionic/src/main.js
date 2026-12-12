import './style.css'
import { App as CapApp } from '@capacitor/app'
import { Share } from '@capacitor/share'
import { startPush, forgetPushDevice } from './push.js'
import { t, initI18n } from './i18n.js'

// Backend: VITE_API_URL from .env.production when building the app; the local backend while developing.
const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080'
const TOKEN_KEY = 'cardice_token'
const CLAIM_KEY = 'cardice_claim' // invitation code waiting for the user to sign up or sign in

const svg = path =>
  `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">${path}</svg>`

const icons = {
  share: svg('<path d="M4 12v7a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-7"/><path d="m16 6-4-4-4 4"/><path d="M12 2v14"/>'),
  check: svg('<path d="m5 12 5 5L20 7"/>'),
  home: svg('<path d="m3 10 9-7 9 7"/><path d="M5 9v12h14V9"/><path d="M9 21v-7h6v7"/>'),
  games: svg('<rect x="3" y="3" width="8" height="8" rx="2"/><rect x="13" y="3" width="8" height="8" rx="2"/><rect x="3" y="13" width="8" height="8" rx="2"/><rect x="13" y="13" width="8" height="8" rx="2"/>'),
  matches: svg('<rect x="4" y="4" width="16" height="16" rx="4"/><circle cx="8" cy="8" r="1"/><circle cx="16" cy="8" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="8" cy="16" r="1"/><circle cx="16" cy="16" r="1"/>'),
  friends: svg('<path d="M16 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="10" cy="7" r="4"/><path d="M20 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>'),
  profile: svg('<circle cx="12" cy="8" r="4"/><path d="M4 21v-2a8 8 0 0 1 16 0v2"/>'),
  arrow: svg('<path d="M5 12h14"/><path d="m12 5 7 7-7 7"/>'),
  plus: svg('<path d="M12 5v14"/><path d="M5 12h14"/>'),
  trash: svg('<path d="M3 6h18"/><path d="M8 6V4h8v2"/><path d="M19 6l-1 14H6L5 6"/>'),
  close: svg('<path d="M18 6 6 18"/><path d="m6 6 12 12"/>'),
  gear: svg('<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33h0a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51h0a1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82v0a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/>'),
  user: svg('<circle cx="12" cy="8" r="4"/><path d="M4 21v-2a8 8 0 0 1 16 0v2"/>'),
  back: svg('<path d="m15 18-6-6 6-6"/>'),
  chevron: svg('<path d="m9 6 6 6-6 6"/>'),
  bell: svg('<path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9"/><path d="M10.3 21a1.94 1.94 0 0 0 3.4 0"/>'),
  lock: svg('<rect x="4" y="11" width="16" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/>'),
  trophy: svg('<path d="M6 3h12v3a6 6 0 0 1-12 0z"/><path d="M10 13h4v4h3v3H7v-3h3z"/>')
}

const pages = {
  home: { label: 'Home', icon: icons.home },
  matches: { label: 'Matches', icon: icons.matches },
  games: { label: 'Library', icon: icons.games },
  friends: { label: 'Friends', icon: icons.friends },
  profile: { label: 'User', icon: icons.profile }
}

// ---------- Estat ----------

const state = {
  me: null,
  page: 'home',
  games: [],
  friends: [],
  guests: [],
  claims: [], // requests from people who want to take over one of my guests
  claimPreview: null, // invitation shown on the sign-in screen
  matches: [],
  form: null, // formulari de partida (nova o edició)
  openFriend: null, // amic amb el panell "afegir a partides" obert
  userView: null, // sub-pantalla oberta a User: null | 'notifications' | 'privacy' | 'delete'
  authMode: 'login'
}

let navId = 0
let searchId = 0
let searchTimer = null

// ---------- Utilitats ----------

const $ = selector => document.querySelector(selector)
const content = () => $('#page-content')

// Tot el text que ve de l'usuari s'escapa abans d'entrar a innerHTML.
function esc(value) {
  return String(value ?? '').replace(/[&<>"']/g, c => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[c]))
}

function fmtDate(iso) {
  if (!iso) return ''
  const [y, m, d] = iso.split('-')
  return `${d}/${m}/${y}`
}

// A match player is a registered user (p.user), a guest of the match creator (p.guest), or a place whose
// account (p.userDeleted) or guest was deleted afterwards.
const removedName = p => (p.userDeleted ? t('Deleted player') : t('Guest (deleted)'))
const playerName = p => (p.user ? p.user.username : p.guest ? p.guest.name : removedName(p))
const playersLabel = n => (n === 1 ? t('1 player') : t('{n} players', { n }))
const isMe = p => Boolean(p.user) && p.user.id === state.me.id
const guestChip = () => `<span class="chip guest-chip">${t('Guest')}</span>`

function today() {
  const d = new Date()
  const pad = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

let toastTimer = null
function toast(message, isError = false) {
  let el = $('#toast')
  if (!el) {
    el = document.createElement('div')
    el.id = 'toast'
    el.setAttribute('role', 'status')
    document.body.appendChild(el)
  }
  el.textContent = message
  el.className = `toast show${isError ? ' error' : ''}`
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { el.className = 'toast' }, 3200)
}

async function api(path, { method = 'GET', body } = {}) {
  const headers = {}
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) headers.Authorization = `Bearer ${token}`
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  let response
  try {
    response = await fetch(`${API_URL}${path}`, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined
    })
  } catch {
    throw new Error(t('Cannot connect to the server.'))
  }

  if (response.status === 401 && !path.startsWith('/auth/')) {
    clearSession()
    renderAuth()
    throw new Error(t('Your session has expired. Please sign in again.'))
  }

  if (!response.ok) {
    const text = await response.text()
    const readable = text && !text.trim().startsWith('{') ? text : t('Something went wrong.')
    throw new Error(readable)
  }

  const type = response.headers.get('content-type') || ''
  return type.includes('json') ? response.json() : null
}

// ---------- Confirmation dialog ----------

// In-app replacement for confirm(): same look as the rest of the app. Resolves to true or false.
let closeDialog = null

function askConfirm(message, { okLabel = t('OK'), danger = false } = {}) {
  closeDialog?.(false)
  return new Promise(resolve => {
    const overlay = document.createElement('div')
    overlay.className = 'dialog-backdrop'
    overlay.innerHTML = `
      <div class="dialog" role="alertdialog" aria-modal="true" aria-labelledby="dialog-text">
        <p id="dialog-text">${esc(message)}</p>
        <div class="dialog-actions">
          <button class="btn" type="button" data-dialog="cancel">${t('Cancel')}</button>
          <button class="btn ${danger ? 'danger-solid' : 'primary'}" type="button" data-dialog="ok">${esc(okLabel)}</button>
        </div>
      </div>
    `
    const finish = value => {
      overlay.remove()
      closeDialog = null
      resolve(value)
    }
    closeDialog = finish
    overlay.addEventListener('click', event => {
      const button = event.target.closest('[data-dialog]')
      if (button) finish(button.dataset.dialog === 'ok')
      else if (event.target === overlay) finish(false)
    })
    document.body.appendChild(overlay)
    overlay.querySelector('[data-dialog="ok"]').focus()
  })
}

// Executa una acció i mostra l'error, si n'hi ha, en un avís.
async function run(action) {
  try {
    await action()
  } catch (error) {
    toast(error.message, true)
  }
}

function clearSession() {
  closeDetail()
  closeDialog?.(false)
  localStorage.removeItem(TOKEN_KEY)
  Object.assign(state, {
    me: null, page: 'home', games: [], friends: [], guests: [], claims: [], matches: [], form: null, openFriend: null, userView: null
  })
}

// ---------- Autenticació ----------

function renderAuth() {
  if (state.authMode === 'forgot' || state.authMode === 'reset') {
    renderRecovery()
    return
  }

  const login = state.authMode === 'login'

  $('#app').innerHTML = `
    <div class="auth-shell">
      <div class="auth-brand">
        <span class="brand-mark">C</span>
        <span class="auth-title">CARDICE<span class="brand-dot">.</span></span>
      </div>

      <h1 class="auth-heading">${login ? t('Welcome back') : t('Create your account')}</h1>
      ${state.claimPreview ? `
        <div class="invite-banner">
          <strong>${t('{owner} invited you to take over the matches of {guest}.', { owner: esc(state.claimPreview.ownerName), guest: esc(state.claimPreview.guestName) })}</strong>
          <small>${state.claimPreview.matches === 1
            ? t('1 match so far. Create your account (or sign in) and {owner} will be asked to hand it over.', { owner: esc(state.claimPreview.ownerName) })
            : t('{n} matches so far. Create your account (or sign in) and {owner} will be asked to hand them over.', { n: state.claimPreview.matches, owner: esc(state.claimPreview.ownerName) })}</small>
        </div>
      ` : ''}

      <form id="auth-form" class="form" autocomplete="on">
        ${login ? `
          <label class="field">
            <span>${t('Username or email')}</span>
            <input name="identifier" autocomplete="username" autocapitalize="none" autocorrect="off"
              spellcheck="false" required />
          </label>
        ` : `
          <label class="field">
            <span>${t('Username')}</span>
            <input name="username" autocomplete="username" autocapitalize="none" autocorrect="off"
              spellcheck="false" minlength="3" maxlength="30" required />
          </label>
          <label class="field">
            <span>${t('Email')}</span>
            <input name="email" type="email" autocomplete="email" maxlength="120" required />
          </label>
        `}
        <label class="field">
          <span>${t('Password')}</span>
          <input name="password" type="password" autocomplete="${login ? 'current-password' : 'new-password'}"
            minlength="${login ? 1 : 6}" maxlength="72" required />
        </label>
        <button class="btn primary" type="submit">${login ? t('Sign in') : t('Sign up')}</button>
      </form>

      ${login ? `
        <p class="auth-switch">
          <button class="link" type="button" data-action="auth-forgot">${t('Forgot your password?')}</button>
        </p>
      ` : ''}

      <p class="auth-switch">
        ${login ? t('Don\'t have an account yet?') : t('Already have an account?')}
        <button class="link" type="button" data-action="auth-toggle">${login ? t('Sign up') : t('Sign in')}</button>
      </p>
    </div>
  `
}

// Recuperació en dos passos: primer es demana el codi i després s'usa per posar la contrasenya nova.
function renderRecovery() {
  const forgot = state.authMode === 'forgot'

  $('#app').innerHTML = `
    <div class="auth-shell">
      <div class="auth-brand">
        <span class="brand-mark">C</span>
        <span class="auth-title">CARDICE<span class="brand-dot">.</span></span>
      </div>

      <h1 class="auth-heading">${forgot ? t('Recover your account') : t('New password')}</h1>
      <p class="hint">${forgot
        ? t('We\'ll email you a 6-digit code.')
        : t('If {email} has an account, it will receive a code. It expires in 15 minutes.', { email: esc(state.resetEmail) })}</p>

      <form id="${forgot ? 'forgot-form' : 'reset-form'}" class="form">
        ${forgot ? `
          <label class="field">
            <span>${t('Email')}</span>
            <input name="email" type="email" autocomplete="email" maxlength="120" required />
          </label>
        ` : `
          <label class="field">
            <span>${t('Code')}</span>
            <input name="code" inputmode="numeric" autocomplete="one-time-code" maxlength="6" required />
          </label>
          <label class="field">
            <span>${t('New password')}</span>
            <input name="password" type="password" autocomplete="new-password" minlength="6" maxlength="72" required />
          </label>
        `}
        <button class="btn primary" type="submit">${forgot ? t('Send code') : t('Change password')}</button>
      </form>

      <p class="auth-switch">
        <button class="link" type="button" data-action="auth-back">${t('Back to sign in')}</button>
      </p>
    </div>
  `
}

async function submitForgot(form) {
  const email = form.elements.email.value.trim()
  await api('/auth/forgot-password', { method: 'POST', body: { email } })
  state.resetEmail = email
  state.authMode = 'reset'
  renderAuth()
}

async function submitReset(form) {
  await api('/auth/reset-password', {
    method: 'POST',
    body: { email: state.resetEmail, code: form.elements.code.value, password: form.elements.password.value }
  })
  state.authMode = 'login'
  renderAuth()
  toast(t('Password changed. You can sign in now.'))
}

async function submitAuth(form) {
  const data = Object.fromEntries(new FormData(form))
  const login = state.authMode === 'login'

  // Phone keyboards often add a space after a suggested word: it is not part of the name.
  const result = await api(login ? '/auth/login' : '/auth/register', {
    method: 'POST',
    body: login
      ? { identifier: data.identifier.trim(), password: data.password }
      : { username: data.username.trim(), email: data.email.trim(), password: data.password }
  })

  localStorage.setItem(TOKEN_KEY, result.token)
  state.me = result.user
  state.page = 'home'
  state.claimPreview = null
  renderShell()
  await sendPendingClaim()
}

async function logout() {
  await forgetPushDevice(api)
  try {
    await api('/auth/logout', { method: 'POST' })
  } catch {
    // Si falla, igualment tanquem la sessió en aquest dispositiu.
  }
  clearSession()
  state.authMode = 'login'
  renderAuth()
}

// ---------- Estructura general ----------

function renderShell() {
  $('#app').innerHTML = `
    <div class="app-shell">
      <header class="topbar">
        <a class="brand" href="#" data-page="home" aria-label="${t('Cardice, home')}">
          <span class="brand-mark">C</span>
          <span>CARDICE<span class="brand-dot">.</span></span>
        </a>
      </header>

      <main id="page-content" class="page-content"></main>

      <nav class="bottom-nav" aria-label="${t('Main navigation')}">
        ${Object.entries(pages).map(([key, page]) => `
          <button class="nav-item" data-page="${key}" type="button">
            <span class="nav-icon">${page.icon}</span>
            <span>${t(page.label)}</span>
          </button>
        `).join('')}
      </nav>
    </div>
  `
  showPage(state.page)
  startPush(api, page => {
    if (state.me && pages[page]) {
      state.form = null
      showPage(page)
    }
  })
}

async function showPage(page) {
  state.page = page
  const id = ++navId

  document.querySelectorAll('.nav-item').forEach(button => {
    const active = button.dataset.page === page
    button.classList.toggle('active', active)
    if (active) button.setAttribute('aria-current', 'page')
    else button.removeAttribute('aria-current')
  })

  const renderers = {
    home: renderHome,
    matches: renderMatches,
    games: renderGames,
    friends: renderFriends,
    profile: renderProfile
  }

  content().innerHTML = `<p class="muted center">${t('Loading...')}</p>`

  if (page !== 'friends') refreshClaimBadge() // Friends loads the requests itself

  try {
    await renderers[page](() => id === navId)
  } catch (error) {
    if (id !== navId) return
    // The session ended while loading: the sign-in screen is already showing, so just say why.
    if (!content()) {
      toast(error.message, true)
      return
    }
    content().innerHTML = `
      <section class="page">
        <p class="error-text">${esc(error.message)}</p>
        <button class="btn" type="button" data-page="${esc(page)}">${t('Try again')}</button>
      </section>
    `
  }
}

// Dot on the Friends tab while somebody is waiting for an answer to a guest claim.
function showClaimBadge() {
  const item = document.querySelector('.nav-item[data-page="friends"]')
  if (!item) return
  const n = state.claims.length
  item.classList.toggle('has-badge', n > 0)
  if (n > 0) item.setAttribute('aria-label', n === 1 ? t('Friends, 1 request waiting') : t('Friends, {n} requests waiting', { n }))
  else item.removeAttribute('aria-label')
}

async function refreshClaimBadge() {
  if (!state.me) return
  try {
    state.claims = await api('/me/claims')
    showClaimBadge()
  } catch {
    // Not worth an error: the requests also show up in Friends.
  }
}

// ---------- Inici ----------

async function renderHome(isCurrent = () => true) {
  const [games, matches] = await Promise.all([api('/me/games'), api('/matches')])
  if (!isCurrent()) return
  state.games = games
  state.matches = matches

  const hour = new Date().getHours()
  const greeting = hour < 12 ? t('Good morning') : hour < 20 ? t('Good afternoon') : t('Good evening')
  const last = [...matches].sort((a, b) =>
    (b.playedAt || '').localeCompare(a.playedAt || '') || b.id - a.id)[0]
  const winner = last && last.players.find(p => p.position === 1)

  content().innerHTML = `
    <div class="home">
      <section class="greeting">
        <small>${greeting}, ${esc(state.me.username)}</small>
        <h1>${t('What are you playing today?')}</h1>
      </section>

      <section class="hero">
        <div class="hero-copy">
          <h2>${t('Log a new match')}</h2>
          <p>${t('Note who played and who won.')}</p>
        </div>
        <button class="btn dark" type="button" data-action="home-new-match">${icons.plus}<span>${t('New match')}</span></button>
        <svg class="hero-die" viewBox="0 0 116 116" aria-hidden="true">
          <rect width="116" height="116" rx="28" fill="#ffc23d"/>
          <circle cx="32" cy="32" r="9" fill="#17171c"/><circle cx="84" cy="32" r="9" fill="#17171c"/>
          <circle cx="58" cy="58" r="9" fill="#17171c"/>
          <circle cx="32" cy="84" r="9" fill="#17171c"/><circle cx="84" cy="84" r="9" fill="#17171c"/>
        </svg>
      </section>

      <section class="home-section">
        <div class="section-row">
          <h2>${t('Your library')}</h2>
          <button class="link" type="button" data-page="games">${t('See all')}</button>
        </div>
        ${games.length === 0 ? `
          <div class="empty-card">
            <p>${t('You have no games yet. Add your first one!')}</p>
            <button class="btn primary small" type="button" data-page="games">${t('Go to Library')}</button>
          </div>
        ` : `
          <div class="carousel">
            ${games.slice(0, 10).map(game => `
              <${game.bggId ? 'button type="button" data-action="bgg-detail" data-id="' + game.bggId + '"' : 'div'} class="tile">
                ${game.thumbnail && game.thumbnail.startsWith('https://')
                  ? `<img class="tile-cover" src="${esc(game.thumbnail)}" alt="" loading="lazy" />`
                  : `<span class="tile-cover">${esc(game.name.charAt(0).toUpperCase())}</span>`}
                <strong>${esc(game.name)}</strong>
              </${game.bggId ? 'button' : 'div'}>
            `).join('')}
          </div>
        `}
      </section>

      ${last ? `
        <section class="home-section">
          <div class="section-row">
            <h2>${t('Last match')}</h2>
            <button class="link" type="button" data-page="matches">${t('History')}</button>
          </div>
          <div class="last-match">
            <span class="menu-icon">${icons.matches}</span>
            <span class="last-match-copy">
              <strong>${esc(last.game.name)}</strong>
              <small>${fmtDate(last.playedAt)} · ${playersLabel(last.players.length)}</small>
            </span>
            ${winner ? `<span class="winner-chip">${icons.trophy}${esc(playerName(winner))}</span>` : ''}
          </div>
        </section>
      ` : ''}
    </div>
  `
}

// ---------- Guest invitations ----------

// The invitation code inside a link (https://.../claim/<code> or cardice://claim/<code>) or typed by hand.
function extractClaimCode(text) {
  const value = String(text || '').trim()
  const fromLink = value.match(/claim\/([A-Za-z0-9_-]{20,64})/)
  if (fromLink) return fromLink[1]
  return /^[A-Za-z0-9_-]{20,64}$/.test(value) ? value : null
}

// A link was opened: remember the code, then ask to sign up or send the request.
async function handleClaimLink(url) {
  const code = extractClaimCode(url)
  if (!code) return
  localStorage.setItem(CLAIM_KEY, code)
  await run(async () => {
    if (state.me) {
      await confirmAndSendClaim(code)
    } else {
      try {
        state.claimPreview = await api(`/invites/${code}`)
      } catch (error) {
        localStorage.removeItem(CLAIM_KEY)
        throw error
      }
      state.authMode = 'register'
      renderAuth()
    }
  })
}

async function confirmAndSendClaim(code) {
  const preview = await api(`/invites/${code}`)
  const question = t('Take over the matches of "{guest}"? {owner} will have to accept.',
    { guest: preview.guestName, owner: preview.ownerName })
  if (!(await askConfirm(question, { okLabel: t('Send request') }))) return
  await sendClaim(code)
}

async function sendClaim(code) {
  const claim = await api('/me/claims', { method: 'POST', body: { code } })
  localStorage.removeItem(CLAIM_KEY)
  toast(t('Request sent. It is up to the owner of "{guest}" to accept it.', { guest: claim.guestName }))
}

// Right after signing up or in with an invitation waiting.
async function sendPendingClaim() {
  const code = localStorage.getItem(CLAIM_KEY)
  if (!code) return
  await run(async () => {
    try {
      await sendClaim(code)
    } catch (error) {
      localStorage.removeItem(CLAIM_KEY)
      throw error
    }
  })
}

// ---------- Jocs ----------

async function renderGames(isCurrent = () => true) {
  const [games, catalog] = await Promise.all([api('/me/games'), api('/games')])
  if (!isCurrent()) return
  state.games = games

  // Suggeriments del camp "joc propi": jocs del catàleg que encara no tens (sense repetits).
  const ownedNames = new Set(games.map(g => g.name.toLowerCase()))
  const suggestions = [...new Set(catalog.map(g => g.name).filter(Boolean))]
    .filter(name => !ownedNames.has(name.toLowerCase()))

  content().innerHTML = `
    <section class="page">
      <h1 class="page-title">${t('Library')}</h1>

      <form id="bgg-form" class="inline-form">
        <input id="bgg-search" type="search" placeholder="${t('Search for a game (e.g. Catan)')}"
          autocomplete="off" maxlength="100" aria-label="${t('Search games')}" required />
        <button class="btn primary" type="submit">${t('Search')}</button>
      </form>
      <div id="bgg-results" class="card-list"></div>

      <div class="section-head">
        <h2 class="section-title">${t('My games')}</h2>
        <button class="btn small primary" type="button" data-action="add-toggle">${icons.plus}<span>${t('Add game')}</span></button>
      </div>

      <div id="add-panel" class="panel" hidden>
        <p class="hint">${t('How would you like to add it?')}</p>
        <div class="choice-row">
          <button class="btn" type="button" data-action="add-search">${t('Search for a game')}</button>
          <button class="btn" type="button" data-action="add-own">${t('Add your own game')}</button>
        </div>
        <form id="game-form" class="inline-form" hidden>
          <input name="name" list="game-catalog" placeholder="${t('Name of your game')}" maxlength="100"
            autocomplete="off" aria-label="${t('Name of your game')}" required />
          <datalist id="game-catalog">
            ${suggestions.map(name => `<option value="${esc(name)}"></option>`).join('')}
          </datalist>
          <button class="btn primary" type="submit">${icons.plus}<span>${t('Add')}</span></button>
        </form>
      </div>

      ${games.length === 0 ? `<p class="muted">${t('You have no games yet. Add your first one!')}</p>` : `
        <div class="card-list">
          ${games.map(game => `
            <article class="card row">
              ${game.bggId ? `
                <button class="game-open" type="button" data-action="bgg-detail" data-id="${game.bggId}">
                  ${cover(game.thumbnail)}
                  ${gameSummary(game.name, game.publishYear, game.author)}
                </button>
              ` : `
                <div class="game-open">
                  ${cover(null)}
                  ${gameSummary(game.name)}
                </div>
                <span class="chip">${t('Own')}</span>
              `}
              <button class="icon-btn danger" type="button" data-action="game-delete"
                data-id="${game.id}" aria-label="${t('Delete {name}', { name: esc(game.name) })}">${icons.trash}</button>
            </article>
          `).join('')}
        </div>
      `}
      <p class="hint">${t('Search data from')} <a href="https://boardgamegeek.com" target="_blank" rel="noopener">BoardGameGeek</a>.</p>
    </section>
  `
}

function cover(url) {
  return url && url.startsWith('https://')
    ? `<img class="cover" src="${esc(url)}" alt="" loading="lazy" />`
    : `<span class="cover menu-icon">${icons.games}</span>`
}

function gameSummary(name, year, author) {
  const meta = [year, author].filter(Boolean).join(' · ')
  return `
    <span class="grow">
      <strong>${esc(name)}</strong>
      ${meta ? `<small class="block muted">${esc(meta)}</small>` : ''}
    </span>
  `
}

// ---------- Fitxa d'un joc de BGG ----------

let detailId = 0

function closeDetail() {
  detailId++
  $('#game-detail')?.remove()
}

function fact(label, value) {
  return value ? `<div class="fact"><small>${label}</small><strong>${esc(value)}</strong></div>` : ''
}

function tags(label, values) {
  return values.length ? `
    <h2 class="section-title">${label}</h2>
    <div class="tag-list">${values.map(v => `<span class="chip">${esc(v)}</span>`).join('')}</div>
  ` : ''
}

// Friends who already have the game in their library (null: the list could not be loaded).
function friendsWithGame(owners) {
  if (!owners) return ''
  return `
    <div class="owners">
      <h2 class="section-title">${t('Friends who have it')}</h2>
      ${owners.length === 0
        ? `<p class="muted">${t('None of your friends has it yet.')}</p>`
        : `<div class="owner-list">
            ${owners.map(u => `
              <span class="owner">
                <span class="avatar small" aria-hidden="true">${esc(u.username.charAt(0).toUpperCase())}</span>
                <span>${esc(u.username)}</span>
              </span>
            `).join('')}
          </div>`}
    </div>
  `
}

// S'obri per damunt de la pàgina per no perdre els resultats de la cerca en tornar.
async function openDetail(bggId) {
  closeDetail()
  const id = detailId
  const overlay = document.createElement('div')
  overlay.id = 'game-detail'
  overlay.innerHTML = `
    <div class="detail-sheet">
      <button class="btn small" type="button" data-action="detail-close">${icons.close}<span>${t('Close')}</span></button>
      <div id="detail-body"><p class="muted center">${t('Loading...')}</p></div>
    </div>
  `
  document.body.appendChild(overlay)

  let game, owners
  try {
    // Which friends have it: if that part fails, the sheet still shows, just without the list.
    ;[game, owners] = await Promise.all([
      api(`/bgg/games/${bggId}`),
      api(`/me/friends/with-game/${bggId}`).catch(() => null)
    ])
  } catch (error) {
    if (id === detailId) $('#detail-body').innerHTML = `<p class="error-text">${esc(error.message)}</p>`
    return
  }
  if (id !== detailId) return

  const players = game.minPlayers && game.maxPlayers && game.minPlayers !== game.maxPlayers
    ? `${game.minPlayers}-${game.maxPlayers}`
    : game.minPlayers || game.maxPlayers
  const owned = state.games.some(g => g.bggId === game.id)

  $('#detail-body').innerHTML = `
    <section class="page">
      ${game.image ? `<img class="detail-image" src="${esc(game.image)}" alt="${esc(game.name)}" />` : ''}
      <h1 class="page-title">${esc(game.name)}</h1>
      <p class="muted">${esc([game.year, game.authors.join(', ')].filter(Boolean).join(' · '))}</p>

      ${owned
        ? `<span class="chip">${t('You own it')}</span>`
        : `<button class="btn primary" type="button" data-action="bgg-add"
            data-id="${game.id}" data-name="${esc(game.name)}">${t('Add to my library')}</button>`}

      ${friendsWithGame(owners)}

      <div class="fact-grid">
        ${fact(t('Players'), players)}
        ${fact(t('Duration'), game.playingTime && `${game.playingTime} min`)}
        ${fact(t('Age'), game.minAge && `${game.minAge}+`)}
        ${fact(t('Rating'), game.rating && `${Number(game.rating).toFixed(1)} / 10`)}
        ${fact(t('Difficulty'), game.weight && `${Number(game.weight).toFixed(1)} / 5`)}
      </div>

      ${game.description ? `<h2 class="section-title">${t('Description')}</h2><p class="description">${esc(game.description)}</p>` : ''}
      ${tags(t('Categories'), game.categories)}
      ${tags(t('Mechanics'), game.mechanics)}
      ${tags(t('Publishers'), game.publishers.slice(0, 8))}

      <p class="hint">${t('Data from')} <a href="https://boardgamegeek.com/boardgame/${game.id}" target="_blank"
        rel="noopener">BoardGameGeek</a>.</p>
    </section>
  `
}

async function addGame(name, bggId = null) {
  const game = await api('/me/games', { method: 'POST', body: { name, bggId } })
  toast(t('"{name}" added to your library', { name: game.name }))

  // Keep the search (text, results and scroll) so several games can be added in a row.
  const query = $('#bgg-search')?.value ?? ''
  const results = $('#bgg-results')?.innerHTML ?? ''
  const scroll = window.scrollY
  await renderGames()
  if (!$('#bgg-results')) return
  $('#bgg-search').value = query
  $('#bgg-results').innerHTML = results
  if (game.bggId) {
    $('#bgg-results').querySelectorAll(`[data-action="bgg-add"][data-id="${game.bggId}"]`).forEach(button => {
      button.outerHTML = `<span class="chip">${t('You own it')}</span>`
    })
  }
  window.scrollTo(0, scroll)
}

let bggSearchId = 0

async function runBggSearch(query) {
  const target = $('#bgg-results')
  if (!target) return
  const id = ++bggSearchId
  const q = query.trim()

  if (q.length < 2) {
    target.innerHTML = q.length ? `<p class="hint">${t('Type at least 2 letters.')}</p>` : ''
    return
  }

  const owned = new Set(state.games.map(g => g.bggId).filter(Boolean))
  target.innerHTML = `<p class="muted">${t('Searching...')}</p>`

  try {
    const results = await api(`/bgg/search?q=${encodeURIComponent(q)}`)
    if (id !== bggSearchId || !$('#bgg-results')) return

    $('#bgg-results').innerHTML = results.length === 0
      ? `<p class="muted">${t('No games found. You can add it as your own game.')}</p>`
      : results.map(r => `
        <article class="card row">
          <button class="game-open" type="button" data-action="bgg-detail" data-id="${r.id}">
            ${cover(r.thumbnail)}
            ${gameSummary(r.name, r.year, r.authors.join(', '))}
          </button>
          ${owned.has(r.id)
            ? `<span class="chip">${t('You own it')}</span>`
            : `<button class="btn small primary" type="button" data-action="bgg-add"
                data-id="${r.id}" data-name="${esc(r.name)}">${t('Add')}</button>`}
        </article>
      `).join('')
  } catch (error) {
    if (id === bggSearchId && $('#bgg-results')) {
      $('#bgg-results').innerHTML = `<p class="error-text">${esc(error.message)}</p>`
    }
  }
}

async function deleteGame(id) {
  const game = state.games.find(g => g.id === id)
  const question = t('Remove "{name}" from your library?', { name: game ? game.name : t('this game') })
  if (!(await askConfirm(question, { okLabel: t('Remove'), danger: true }))) return
  await api(`/me/games/${id}`, { method: 'DELETE' })
  await renderGames()
}

// ---------- Partides ----------

async function loadMatchData() {
  const [matches, games, friends, guests] = await Promise.all([
    api('/matches'), api('/me/games'), api('/me/friends'), api('/me/guests')
  ])
  state.matches = matches
  state.games = games
  state.friends = friends
  state.guests = guests
}

async function renderMatches(isCurrent = () => true) {
  await loadMatchData()
  if (!isCurrent()) return
  drawMatches()
}

function drawMatches() {
  if (state.form) {
    drawMatchForm()
    return
  }

  content().innerHTML = `
    <section class="page">
      <div class="page-head">
        <h1 class="page-title">${t('Matches')}</h1>
        <button class="btn primary" type="button" data-action="match-new">${icons.plus}<span>${t('Add match')}</span></button>
      </div>

      ${state.matches.length === 0
        ? `<p class="muted">${t('No matches yet. Log your first one!')}</p>`
        : `<div class="card-list">${state.matches.map(matchCard).join('')}</div>`}
    </section>
  `
}

function matchCard(match) {
  const mine = match.createdBy && match.createdBy.id === state.me.id
  const addable = state.friends.filter(f => !match.players.some(p => p.user && p.user.id === f.id))
  const actions = `
    ${addable.length ? `
      <select data-add-select aria-label="${t('Friend to add')}">
        ${addable.map(f => `<option value="${f.id}">${esc(f.username)}</option>`).join('')}
      </select>
      <button class="btn small" type="button" data-action="match-add-player">${t('Add player')}</button>
    ` : ''}
    ${mine ? `
      <button class="btn small" type="button" data-action="match-edit">${t('Edit result')}</button>
      <button class="btn small danger" type="button" data-action="match-delete">${t('Delete')}</button>
    ` : ''}
  `

  return `
    <article class="card" data-match="${match.id}">
      <div class="card-head">
        <strong>${esc(match.game.name)}</strong>
        <small>${fmtDate(match.playedAt)}</small>
      </div>

      <ol class="result-list">
        ${match.players.map(p => `
          <li class="${p.position === 1 ? 'winner' : ''}">
            <span class="pos">${p.position ?? '–'}</span>
            <span class="pname">${esc(playerName(p))}${isMe(p) ? ` (${t('you')})` : ''}${p.guest ? guestChip() : ''}</span>
            <span class="pscore">${p.score ?? ''}</span>
          </li>
        `).join('')}
      </ol>

      ${actions.trim() ? `<div class="card-actions">${actions}</div>` : ''}
    </article>
  `
}

// A player of the match form. key is 'u<id>' for a user, 'g<id>' for a guest and 'd<id>' for a removed place.
// Takes a match player ({ id, user, guest, userDeleted }) or just { user } / { guest }.
function formPlayer({ id, user, guest, userDeleted }, score = '') {
  if (user) {
    return { key: `u${user.id}`, userId: user.id, guestId: null, keptId: null, username: user.username, isGuest: false, score }
  }
  if (guest) {
    return { key: `g${guest.id}`, userId: null, guestId: guest.id, keptId: null, username: guest.name, isGuest: true, score }
  }
  // A guest or an account deleted after the match: the place keeps its score and result. id is the match player's.
  return { key: `d${id}`, userId: null, guestId: null, keptId: id, username: removedName({ userDeleted }), isGuest: false, score }
}

function startMatchForm(match) {
  if (match) {
    const winner = match.players.find(p => p.position === 1)
    state.form = {
      id: match.id,
      gameId: String(match.game.id),
      gameName: match.game.name,
      playedAt: match.playedAt || today(),
      players: match.players.map(p => formPlayer(p, p.score ?? '')),
      winnerKey: winner ? formPlayer(winner).key : null
    }
  } else {
    state.form = {
      id: null,
      gameId: state.games.length ? String(state.games[0].id) : '',
      gameName: '',
      playedAt: today(),
      players: [formPlayer({ user: state.me })],
      winnerKey: null
    }
  }
  drawMatchForm()
}

function drawMatchForm() {
  const f = state.form

  // En editar, el joc de la partida pot no ser a la col·lecció actual.
  const gameOptions = [...state.games]
  if (f.id && f.gameName && !gameOptions.some(g => String(g.id) === f.gameId)) {
    gameOptions.push({ id: f.gameId, name: f.gameName })
  }

  const userCandidates = [{ id: state.me.id, username: `${state.me.username} (${t('you')})` }, ...state.friends]
    .filter(u => !f.players.some(p => p.key === `u${u.id}`))
  const guestCandidates = state.guests.filter(g => !f.players.some(p => p.key === `g${g.id}`))

  content().innerHTML = `
    <section class="page">
      <h1 class="page-title">${f.id ? t('Edit match') : t('New match')}</h1>

      ${gameOptions.length === 0 ? `
        <p class="muted">${t('You need to add a game to your library first.')}</p>
        <button class="btn primary" type="button" data-action="match-cancel" data-page="games">${t('Go to Library')}</button>
      ` : `
        <form id="match-form" class="form">
          <label class="field">
            <span>${t('Game')}</span>
            <select id="mf-game">
              ${gameOptions.map(g => `
                <option value="${esc(g.id)}" ${String(g.id) === f.gameId ? 'selected' : ''}>${esc(g.name)}</option>
              `).join('')}
            </select>
          </label>

          <label class="field">
            <span>${t('Date')}</span>
            <input id="mf-date" type="date" value="${esc(f.playedAt)}" max="${today()}" required />
          </label>

          <div class="field">
            <span>${t('Players and result')}</span>
            <p class="hint">${t('Enter each player\'s score or pick the winner. If there are scores, the ranking is worked out automatically.')}</p>
            <div class="player-list">
              ${f.players.map(p => `
                <div class="player-row">
                  <label class="winner-pick" title="${t('Winner')}">
                    <input type="radio" name="mf-winner" value="${p.key}" ${f.winnerKey === p.key ? 'checked' : ''} />
                    <span>${t('Winner')}</span>
                  </label>
                  <span class="pname">${esc(p.username)}${p.isGuest ? guestChip() : ''}</span>
                  <input class="score-input" type="number" step="1" inputmode="numeric" placeholder="${t('Points')}"
                    data-score="${p.key}" value="${esc(p.score)}" aria-label="${t('Score of {name}', { name: esc(p.username) })}" />
                  <button class="icon-btn" type="button" data-action="mf-remove-player" data-key="${p.key}"
                    aria-label="${t('Remove {name}', { name: esc(p.username) })}">${icons.close}</button>
                </div>
              `).join('')}
            </div>
          </div>

          ${userCandidates.length || guestCandidates.length ? `
            <div class="inline-form">
              <select id="mf-candidate" aria-label="${t('Player to add')}">
                ${userCandidates.length ? `<optgroup label="${t('Friends')}">
                  ${userCandidates.map(u => `<option value="u${u.id}">${esc(u.username)}</option>`).join('')}
                </optgroup>` : ''}
                ${guestCandidates.length ? `<optgroup label="${t('Guests')}">
                  ${guestCandidates.map(g => `<option value="g${g.id}">${esc(g.name)}</option>`).join('')}
                </optgroup>` : ''}
              </select>
              <button class="btn" type="button" data-action="mf-add-player">${t('Add player')}</button>
            </div>
          ` : ''}
          <div class="inline-form">
            <input id="mf-new-guest" placeholder="${t('New guest name')}" maxlength="30" autocomplete="off"
              aria-label="${t('New guest name')}" />
            <button class="btn" type="button" data-action="mf-new-guest">${icons.plus}<span>${t('Add guest')}</span></button>
          </div>
          ${state.friends.length === 0 ? `<p class="hint">${t('Add friends in the Friends tab to play with them.')}</p>` : ''}

          <div class="actions">
            <button class="btn" type="button" data-action="match-cancel">${t('Cancel')}</button>
            <button class="btn primary" type="submit">${t('Save')}</button>
          </div>
        </form>
      `}
    </section>
  `
}

// Recull el que hi ha escrit al formulari abans de tornar-lo a pintar.
function syncMatchForm() {
  const f = state.form
  if (!f || !$('#match-form')) return
  f.gameId = $('#mf-game').value
  f.playedAt = $('#mf-date').value
  f.players.forEach(p => {
    const input = document.querySelector(`[data-score="${p.key}"]`)
    if (input) p.score = input.value
  })
  const checked = document.querySelector('input[name="mf-winner"]:checked')
  f.winnerKey = checked ? checked.value : null
}

function computePositions(players, winnerKey) {
  const scored = players.filter(p => p.score !== '' && Number.isFinite(Number(p.score)))
  const positions = new Map()

  if (scored.length > 0) {
    players.forEach(p => {
      if (scored.includes(p)) {
        positions.set(p.key, 1 + scored.filter(o => Number(o.score) > Number(p.score)).length)
      } else {
        positions.set(p.key, scored.length + 1)
      }
    })
  } else if (winnerKey !== null) {
    players.forEach(p => positions.set(p.key, p.key === winnerKey ? 1 : 2))
  }
  return positions
}

async function saveMatch() {
  syncMatchForm()
  const f = state.form

  if (!f.gameId) throw new Error(t('Pick a game.'))
  if (f.players.length === 0) throw new Error(t('Add at least one player.'))

  const positions = computePositions(f.players, f.winnerKey)
  const body = {
    gameId: Number(f.gameId),
    playedAt: f.playedAt || null,
    players: f.players.map(p => ({
      userId: p.userId,
      guestId: p.guestId,
      keptPlayerId: p.keptId,
      score: p.score === '' ? null : Math.trunc(Number(p.score)),
      position: positions.get(p.key) ?? null
    }))
  }

  await api(f.id ? `/matches/${f.id}` : '/matches', { method: f.id ? 'PUT' : 'POST', body })
  state.form = null
  toast(t('Match saved'))
  await renderMatches()
}

async function deleteMatch(id) {
  if (!(await askConfirm(t('Delete this match?'), { okLabel: t('Delete'), danger: true }))) return
  await api(`/matches/${id}`, { method: 'DELETE' })
  await renderMatches()
}

async function addPlayerToMatch(matchId, userId) {
  await api(`/matches/${matchId}/players`, { method: 'POST', body: { userId } })
  toast(t('Player added to the match'))
}

// ---------- Amics ----------

async function renderFriends(isCurrent = () => true) {
  const [friends, matches, guests, claims] = await Promise.all([
    api('/me/friends'), api('/matches'), api('/me/guests'), api('/me/claims')
  ])
  if (!isCurrent()) return
  state.friends = friends
  state.matches = matches
  state.guests = guests
  state.claims = claims
  showClaimBadge()
  drawFriends()
}

function drawFriends() {
  const searchValue = $('#friend-search') ? $('#friend-search').value : ''

  content().innerHTML = `
    <section class="page">
      <h1 class="page-title">${t('Friends')}</h1>

      <input id="friend-search" class="search" type="search" placeholder="${t('Search users by name')}"
        value="${esc(searchValue)}" autocomplete="off" aria-label="${t('Search users')}" />
      <div id="search-results" class="card-list"></div>

      <h2 class="section-title">${t('My friends')}</h2>
      ${state.friends.length === 0
        ? `<p class="muted">${t('You have no friends yet. Search for someone by username.')}</p>`
        : `<div class="card-list">${state.friends.map(friendCard).join('')}</div>`}

      ${state.claims.length ? `
        <h2 class="section-title">${t('Claim requests')}</h2>
        <div class="card-list">${state.claims.map(claimCard).join('')}</div>
      ` : ''}

      <h2 class="section-title">${t('Guests')}</h2>
      <p class="hint">${t('People who play with you but don\'t have the app. Only you can add them to your matches; the other players see them marked as guests.')}</p>
      <form id="guest-form" class="inline-form">
        <input name="name" placeholder="${t('Guest name')}" maxlength="30" autocomplete="off"
          aria-label="${t('Guest name')}" required />
        <button class="btn primary" type="submit">${icons.plus}<span>${t('Add guest')}</span></button>
      </form>
      ${state.guests.length === 0
        ? `<p class="muted">${t('No guests yet.')}</p>`
        : `<div class="card-list">${state.guests.map(guestCard).join('')}</div>`}
    </section>
  `
  if (searchValue) runSearch(searchValue)
}

function guestCard(guest) {
  return `
    <article class="card row">
      <span class="avatar guest">${esc(guest.name.charAt(0).toUpperCase())}</span>
      <div class="grow"><strong>${esc(guest.name)}</strong></div>
      ${guestChip()}
      <button class="icon-btn" type="button" data-action="guest-invite" data-id="${guest.id}"
        aria-label="${t('Invite {name} to claim their matches', { name: esc(guest.name) })}">${icons.share}</button>
      <button class="icon-btn danger" type="button" data-action="guest-delete" data-id="${guest.id}"
        aria-label="${t('Delete {name}', { name: esc(guest.name) })}">${icons.trash}</button>
    </article>
  `
}

function claimCard(claim) {
  return `
    <article class="card">
      <div class="row">
        <span class="avatar">${esc(claim.claimant.username.charAt(0).toUpperCase())}</span>
        <div class="grow">
          <strong>${esc(claim.claimant.username)}</strong>
          <small class="block muted">${t('wants to take over the matches of "{guest}"', { guest: esc(claim.guestName) })}</small>
        </div>
      </div>
      <div class="card-actions">
        <button class="btn small primary" type="button" data-action="claim-accept" data-id="${claim.id}">${icons.check}<span>${t('Accept')}</span></button>
        <button class="btn small" type="button" data-action="claim-reject" data-id="${claim.id}">${t('Decline')}</button>
      </div>
    </article>
  `
}

// New invitation link for a guest, handed to the share sheet (WhatsApp, Messages...).
async function inviteGuest(id) {
  const guest = state.guests.find(g => g.id === id)
  const invite = await api(`/me/guests/${id}/invite`, { method: 'POST' })
  const text = t('Take over the matches of {guest} on Cardice: {url}', { guest: guest ? guest.name : '', url: invite.url })
  try {
    const { value } = await Share.canShare()
    if (value) {
      await Share.share({ title: 'Cardice', text, dialogTitle: t('Invite to Cardice') })
      return
    }
  } catch (error) {
    if (/cancel/i.test(String(error && error.message))) return // closed the share sheet
  }
  await navigator.clipboard.writeText(text)
  toast(t('Link copied. Paste it in a chat.'))
}

async function addGuest(name) {
  const guest = await api('/me/guests', { method: 'POST', body: { name } })
  toast(t('Guest "{name}" added', { name: guest.name }))
  return guest
}

function friendCard(friend) {
  const open = state.openFriend === friend.id
  const shared = state.matches.filter(m => !m.players.some(p => p.user && p.user.id === friend.id))

  return `
    <article class="card">
      <div class="row">
        <span class="avatar">${esc(friend.username.charAt(0).toUpperCase())}</span>
        <div class="grow">
          <strong>${esc(friend.username)}</strong>
          ${friend.description ? `<small class="block muted">${esc(friend.description)}</small>` : ''}
        </div>
        <button class="icon-btn danger" type="button" data-action="friend-remove" data-id="${friend.id}"
          aria-label="${t('Remove {name} from friends', { name: esc(friend.username) })}">${icons.trash}</button>
      </div>
      <div class="card-actions">
        <button class="btn small" type="button" data-action="friend-matches" data-id="${friend.id}">
          ${open ? t('Close') : t('Add to matches')}
        </button>
      </div>
      ${open ? `
        <div class="sub-panel">
          ${shared.length === 0
            ? `<p class="muted small">${t('There are no matches you can add them to.')}</p>`
            : shared.map(m => `
              <div class="row sub-row">
                <span class="grow"><strong>${esc(m.game.name)}</strong> <small class="muted">${fmtDate(m.playedAt)}</small></span>
                <button class="btn small" type="button" data-action="friend-add-to-match"
                  data-id="${friend.id}" data-match-id="${m.id}">${t('Add')}</button>
              </div>
            `).join('')}
        </div>
      ` : ''}
    </article>
  `
}

async function runSearch(query) {
  const target = $('#search-results')
  if (!target) return
  const id = ++searchId
  const q = query.trim()

  if (q.length < 2) {
    target.innerHTML = q.length ? `<p class="hint">${t('Type at least 2 letters.')}</p>` : ''
    return
  }

  try {
    const results = await api(`/users/search?q=${encodeURIComponent(q)}`)
    if (id !== searchId || !$('#search-results')) return

    $('#search-results').innerHTML = results.length === 0
      ? `<p class="muted">${t('No users found.')}</p>`
      : results.map(u => `
        <article class="card row">
          <span class="avatar">${esc(u.username.charAt(0).toUpperCase())}</span>
          <div class="grow">
            <strong>${esc(u.username)}</strong>
            ${u.description ? `<small class="block muted">${esc(u.description)}</small>` : ''}
          </div>
          ${u.friend
            ? `<span class="chip">${t('Friend')}</span>`
            : `<button class="btn small primary" type="button" data-action="friend-add" data-id="${u.id}">${t('Add')}</button>`}
        </article>
      `).join('')
  } catch (error) {
    if (id === searchId && $('#search-results')) {
      $('#search-results').innerHTML = `<p class="error-text">${esc(error.message)}</p>`
    }
  }
}

// ---------- Perfil ----------

async function renderProfile() {
  state.me = await api('/me')
  drawProfile()
}

function drawProfile() {
  const view = state.userView
  if (view === 'settings') drawSettings()
  else if (view === 'account') drawAccount()
  else if (view === 'notifications') drawNotifications()
  else if (view === 'privacy') drawPrivacy()
  else if (view === 'claim') drawClaimGuest()
  else if (view === 'delete') drawDeleteAccount()
  else drawUserHome()
}

// Where the back button of each sub-screen leads, and what it is called.
const USER_PARENT = { settings: null, account: 'settings', notifications: 'settings', privacy: 'settings', claim: 'settings', delete: 'settings' }

function backButton() {
  const label = USER_PARENT[state.userView] === 'settings' ? t('Settings') : state.me.username
  return `<button class="back-btn" type="button" data-action="user-back">${icons.back}<span>${esc(label)}</span></button>`
}

function settingRow(view, icon, label, danger = false) {
  return `
    <button class="setting-row${danger ? ' danger' : ''}" type="button" data-action="user-open" data-view="${view}">
      <span class="menu-icon">${icon}</span>
      <span class="grow">${label}</span>
      <span class="setting-arrow">${icons.chevron}</span>
    </button>
  `
}

function drawUserHome() {
  const me = state.me

  content().innerHTML = `
    <section class="page">
      <h1 class="page-title">${esc(me.username)}</h1>

      <div class="profile-head">
        <span class="avatar big">${esc(me.username.charAt(0).toUpperCase())}</span>
        <small class="muted">${esc(me.email)}</small>
        ${me.description ? `<p class="profile-bio">${esc(me.description)}</p>` : ''}
      </div>

      <div class="setting-list">
        ${settingRow('settings', icons.gear, t('Settings'))}
      </div>

      <button class="btn block-btn" type="button" data-action="logout">${t('Sign out')}</button>
    </section>
  `
}

function drawSettings() {
  content().innerHTML = `
    <section class="page">
      ${backButton()}
      <h1 class="page-title">${t('Settings')}</h1>

      <div class="setting-list">
        ${settingRow('account', icons.user, t('Account'))}
        ${settingRow('notifications', icons.bell, t('Notifications'))}
        ${settingRow('privacy', icons.lock, t('Privacy'))}
        ${settingRow('claim', icons.friends, t('Claim a guest'))}
        ${settingRow('delete', icons.trash, t('Delete account'), true)}
      </div>
    </section>
  `
}

function drawAccount() {
  const me = state.me

  content().innerHTML = `
    <section class="page">
      ${backButton()}
      <h1 class="page-title">${t('Account')}</h1>

      <form id="profile-form" class="form">
        <label class="field">
          <span>${t('Username')}</span>
          <input name="username" value="${esc(me.username)}" autocapitalize="none" autocorrect="off"
            spellcheck="false" minlength="3" maxlength="30" required />
        </label>
        <label class="field">
          <span>${t('Email')}</span>
          <input name="email" type="email" value="${esc(me.email)}" autocomplete="email" maxlength="120" required />
        </label>
        <label class="field">
          <span>${t('Current password')}</span>
          <input name="currentPassword" type="password" autocomplete="current-password" maxlength="72" />
          <small class="hint">${t('Only needed if you change your email.')}</small>
        </label>
        <label class="field">
          <span>${t('Description')}</span>
          <textarea name="description" rows="3" maxlength="500"
            placeholder="${t('Tell us which games you like...')}">${esc(me.description ?? '')}</textarea>
        </label>
        <button class="btn primary" type="submit">${t('Save changes')}</button>
      </form>

      <h2 class="section-title">${t('Password')}</h2>
      <form id="password-form" class="form">
        <label class="field">
          <span>${t('Current password')}</span>
          <input name="currentPassword" type="password" autocomplete="current-password" maxlength="72" required />
        </label>
        <label class="field">
          <span>${t('New password')}</span>
          <input name="newPassword" type="password" autocomplete="new-password" minlength="6" maxlength="72" required />
        </label>
        <button class="btn primary" type="submit">${t('Change password')}</button>
      </form>
    </section>
  `
}

function drawNotifications() {
  const me = state.me

  content().innerHTML = `
    <section class="page">
      ${backButton()}
      <h1 class="page-title">${t('Notifications')}</h1>

      <div class="panel">
        <label class="switch-row">
          <span class="grow"><strong>${t('Match notifications')}</strong>
            <small class="block muted">${t('When someone adds you to a match.')}</small></span>
          <input class="toggle" type="checkbox" data-notify="matches" ${me.notifyMatches ? 'checked' : ''} />
        </label>
        <label class="switch-row">
          <span class="grow"><strong>${t('Friend notifications')}</strong>
            <small class="block muted">${t('When someone adds you as a friend.')}</small></span>
          <input class="toggle" type="checkbox" data-notify="friends" ${me.notifyFriends ? 'checked' : ''} />
        </label>
      </div>
    </section>
  `
}

function drawPrivacy() {
  content().innerHTML = `
    <section class="page">
      ${backButton()}
      <h1 class="page-title">${t('Privacy')}</h1>

      <div class="panel policy-text">
        <h2 class="section-title">${t('Privacy policy')}</h2>
        <p>Lorem ipsum dolor sit amet, consectetur adipiscing elit. Sed do eiusmod tempor incididunt ut
          labore et dolore magna aliqua.</p>
        <p>Ut enim ad minim veniam, quis nostrud exercitation ullamco laboris nisi ut aliquip ex ea commodo
          consequat. Duis aute irure dolor in reprehenderit in voluptate velit esse cillum dolore.</p>
        <p>Excepteur sint occaecat cupidatat non proident, sunt in culpa qui officia deserunt mollit anim id
          est laborum.</p>
      </div>
    </section>
  `
}

function drawClaimGuest() {
  content().innerHTML = `
    <section class="page">
      ${backButton()}
      <h1 class="page-title">${t('Claim a guest')}</h1>

      <div class="panel">
        <p class="hint">${t('Did a friend play with you as a guest? Paste the link or code they sent you. They will be asked to hand the matches over to your account.')}</p>
        <form id="claim-form" class="form">
          <label class="field">
            <span>${t('Link or code')}</span>
            <input name="code" autocomplete="off" autocapitalize="off" required />
          </label>
          <button class="btn primary" type="submit">${t('Send request')}</button>
        </form>
      </div>
    </section>
  `
}

function drawDeleteAccount() {
  content().innerHTML = `
    <section class="page">
      ${backButton()}
      <h1 class="page-title">${t('Delete account')}</h1>

      <div class="panel danger-zone">
        <p class="hint">${t('This permanently deletes your account, your library and your friends. Your matches stay for the other players, with your results shown as a deleted player.')}</p>
        <form id="delete-form" class="form">
          <label class="field">
            <span>${t('Enter your password to confirm')}</span>
            <input name="password" type="password" autocomplete="current-password" maxlength="72" required />
          </label>
          <button class="btn danger" type="submit">${t('Delete permanently')}</button>
        </form>
      </div>
    </section>
  `
}

async function saveProfile(form) {
  const data = Object.fromEntries(new FormData(form))
  state.me = await api('/me', {
    method: 'PUT',
    body: {
      username: data.username.trim(),
      email: data.email.trim(),
      description: data.description,
      currentPassword: data.currentPassword || null
    }
  })
  toast(t('Profile updated'))
  drawProfile()
}

async function changePassword(form) {
  await api('/me/password', {
    method: 'PUT',
    body: { currentPassword: form.elements.currentPassword.value, newPassword: form.elements.newPassword.value }
  })
  form.reset()
  toast(t('Password changed. Your other devices were signed out.'))
}

async function saveNotifications() {
  const matches = $('[data-notify="matches"]').checked
  const friends = $('[data-notify="friends"]').checked
  try {
    state.me = await api('/me/notifications', { method: 'PUT', body: { matches, friends } })
    toast(t('Notification settings saved'))
  } catch (error) {
    // Put the switches back to what the server has.
    $('[data-notify="matches"]').checked = state.me.notifyMatches
    $('[data-notify="friends"]').checked = state.me.notifyFriends
    throw error
  }
}

async function deleteAccount(form) {
  await api('/me', { method: 'DELETE', body: { password: form.elements.password.value } })
  clearSession()
  state.authMode = 'login'
  renderAuth()
  toast(t('Your account has been deleted.'))
}

// ---------- Esdeveniments ----------

document.addEventListener('click', event => {
  const target = event.target.closest('[data-action], [data-page]')
  if (!target) return

  if (target.tagName === 'A') event.preventDefault()

  const { action } = target.dataset
  const id = target.dataset.id ? Number(target.dataset.id) : null
  const card = target.closest('[data-match]')
  const matchId = card ? Number(card.dataset.match) : null

  if (!action) {
    if (state.me) {
      state.form = null
      state.userView = null
      showPage(target.dataset.page)
    }
    return
  }

  run(async () => {
    switch (action) {
      case 'auth-toggle':
        state.authMode = state.authMode === 'login' ? 'register' : 'login'
        renderAuth()
        break
      case 'auth-forgot':
        state.authMode = 'forgot'
        renderAuth()
        break
      case 'auth-back':
        state.authMode = 'login'
        renderAuth()
        break
      case 'home-new-match':
        state.form = null
        await showPage('matches')
        startMatchForm(null)
        break
      case 'user-open':
        state.userView = target.dataset.view
        drawProfile()
        window.scrollTo(0, 0)
        break
      case 'user-back':
        state.userView = USER_PARENT[state.userView] ?? null
        drawProfile()
        window.scrollTo(0, 0)
        break
      case 'logout':
        await logout()
        break
      case 'add-toggle': {
        const panel = $('#add-panel')
        panel.hidden = !panel.hidden
        $('#game-form').hidden = true
        break
      }
      case 'add-search':
        $('#add-panel').hidden = true
        $('#bgg-search').focus()
        $('#bgg-search').scrollIntoView({ block: 'center' })
        break
      case 'add-own':
        $('#game-form').hidden = false
        $('#game-form').elements.name.focus()
        break
      case 'game-delete':
        await deleteGame(id)
        break
      case 'bgg-add':
        await addGame(target.dataset.name, id)
        closeDetail()
        break
      case 'bgg-detail':
        await openDetail(id)
        break
      case 'detail-close':
        closeDetail()
        break
      case 'match-new':
        startMatchForm(null)
        break
      case 'match-edit':
        startMatchForm(state.matches.find(m => m.id === matchId))
        break
      case 'match-delete':
        await deleteMatch(matchId)
        break
      case 'match-cancel':
        state.form = null
        if (target.dataset.page) showPage(target.dataset.page)
        else drawMatches()
        break
      case 'match-add-player': {
        const select = card.querySelector('[data-add-select]')
        await addPlayerToMatch(matchId, Number(select.value))
        await renderMatches()
        break
      }
      case 'mf-add-player': {
        syncMatchForm()
        const key = $('#mf-candidate').value
        const entityId = Number(key.slice(1))
        if (key.startsWith('g')) {
          const guest = state.guests.find(g => g.id === entityId)
          if (guest) state.form.players.push(formPlayer({ guest }))
        } else {
          const user = entityId === state.me.id ? state.me : state.friends.find(f => f.id === entityId)
          if (user) state.form.players.push(formPlayer({ user }))
        }
        drawMatchForm()
        break
      }
      case 'mf-new-guest': {
        syncMatchForm()
        const name = $('#mf-new-guest').value.trim()
        if (!name) throw new Error(t('Type the guest\'s name.'))
        const guest = await addGuest(name)
        state.guests.push(guest)
        state.form.players.push(formPlayer({ guest }))
        drawMatchForm()
        break
      }
      case 'mf-remove-player': {
        syncMatchForm()
        const key = target.dataset.key
        state.form.players = state.form.players.filter(p => p.key !== key)
        if (state.form.winnerKey === key) state.form.winnerKey = null
        drawMatchForm()
        break
      }
      case 'guest-invite':
        await inviteGuest(id)
        break
      case 'claim-accept':
        await api(`/me/claims/${id}/accept`, { method: 'POST' })
        toast(t('Done. The matches are now theirs.'))
        await renderFriends()
        break
      case 'claim-reject':
        await api(`/me/claims/${id}`, { method: 'DELETE' })
        await renderFriends()
        break
      case 'guest-delete': {
        const guest = state.guests.find(g => g.id === id)
        const warning = t('Delete the guest "{name}"? Their matches keep the points and the result, but they will show as "Guest (deleted)". This cannot be undone, and an account will not be able to claim them later.', { name: guest ? guest.name : '' })
        if (!(await askConfirm(warning, { okLabel: t('Delete'), danger: true }))) break
        await api(`/me/guests/${id}`, { method: 'DELETE' })
        await renderFriends()
        break
      }
      case 'friend-add':
        await api(`/me/friends/${id}`, { method: 'POST' })
        toast(t('Friend added'))
        await renderFriends()
        break
      case 'friend-remove':
        if (!(await askConfirm(t('Remove this friend?'), { okLabel: t('Remove'), danger: true }))) break
        await api(`/me/friends/${id}`, { method: 'DELETE' })
        state.openFriend = null
        await renderFriends()
        break
      case 'friend-matches':
        state.openFriend = state.openFriend === id ? null : id
        drawFriends()
        break
      case 'friend-add-to-match':
        await addPlayerToMatch(Number(target.dataset.matchId), id)
        await renderFriends()
        break
    }
  })
})

document.addEventListener('submit', event => {
  event.preventDefault()
  const form = event.target

  run(async () => {
    switch (form.id) {
      case 'auth-form': await submitAuth(form); break
      case 'forgot-form': await submitForgot(form); break
      case 'reset-form': await submitReset(form); break
      case 'game-form': await addGame(form.elements.name.value); break
      // La cerca a BGG va per botó/Enter (no mentre s'escriu) per respectar el límit de peticions.
      case 'bgg-form': await runBggSearch($('#bgg-search').value); break
      case 'match-form': await saveMatch(); break
      case 'profile-form': await saveProfile(form); break
      case 'password-form': await changePassword(form); break
      case 'delete-form': await deleteAccount(form); break
      case 'claim-form': {
        const code = extractClaimCode(form.elements.code.value)
        if (!code) throw new Error(t('That is not a valid link or code.'))
        await sendClaim(code)
        state.userView = 'settings'
        drawProfile()
        break
      }
      case 'guest-form':
        await addGuest(form.elements.name.value)
        await renderFriends()
        break
    }
  })
})

// Enter in the "new guest" box adds the guest instead of saving the whole match.
document.addEventListener('keydown', event => {
  if (event.key === 'Enter' && event.target.id === 'mf-new-guest') {
    event.preventDefault()
    document.querySelector('[data-action="mf-new-guest"]').click()
  }
})

document.addEventListener('change', event => {
  if (event.target.dataset.notify) run(saveNotifications)
})

document.addEventListener('input', event => {
  if (event.target.id === 'friend-search') {
    clearTimeout(searchTimer)
    searchTimer = setTimeout(() => runSearch(event.target.value), 300)
  }
})

// While the keyboard is up, hide the bottom bar: it would sit on top of the keyboard and cover the form.
// The keyboard shrinks the window, so compare with the full height for the current orientation.
const fullHeights = {}
function checkKeyboard() {
  const orientation = screen.orientation?.type?.split('-')[0] ?? 'any'
  fullHeights[orientation] = Math.max(fullHeights[orientation] ?? 0, window.innerHeight)
  document.body.classList.toggle('keyboard-open', window.innerHeight < fullHeights[orientation] * 0.75)
}
window.addEventListener('resize', checkKeyboard)
checkKeyboard()

// ---------- Android back button ----------

// Closes what is open, goes up one level, or leaves the app from Home.
function handleBack() {
  if (closeDialog) {
    closeDialog(false)
    return
  }
  if ($('#game-detail')) {
    closeDetail()
    return
  }
  if (!state.me) {
    if (state.authMode !== 'login') {
      state.authMode = 'login'
      renderAuth()
    } else {
      CapApp.exitApp()
    }
    return
  }
  if (state.page === 'matches' && state.form) {
    state.form = null
    drawMatches()
  } else if (state.page === 'profile' && state.userView) {
    state.userView = USER_PARENT[state.userView] ?? null
    drawProfile()
  } else if (state.page !== 'home') {
    state.form = null
    state.userView = null
    showPage('home')
  } else {
    CapApp.exitApp()
    return
  }
  window.scrollTo(0, 0)
}

// ---------- Arrencada ----------

async function boot() {
  if (!localStorage.getItem(TOKEN_KEY)) {
    renderAuth()
    return
  }
  try {
    state.me = await api('/me')
    renderShell()
  } catch {
    // 401: api() ja ha tancat la sessió i mostrat el login.
    if (!state.me) renderAuth()
  }
}

// Links that open the app: cardice://claim/<code> on the phone, or /claim/<code> in a browser.
async function listenForLinks() {
  try {
    await CapApp.addListener('backButton', handleBack)
    // Back in the app after a while: new claim requests may be waiting.
    await CapApp.addListener('resume', refreshClaimBadge)
    await CapApp.addListener('appUrlOpen', ({ url }) => handleClaimLink(url))
    const launch = await CapApp.getLaunchUrl()
    if (launch && launch.url) await handleClaimLink(launch.url)
  } catch {
    // No native layer (plain browser): nothing to listen to.
  }
  if (/\/claim\//.test(location.pathname)) {
    await handleClaimLink(location.pathname)
    history.replaceState(null, '', '/')
  }
}

initI18n().then(boot).then(listenForLinks)
