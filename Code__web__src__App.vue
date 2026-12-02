<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { onAuthStateChanged, sendPasswordResetEmail, signInWithEmailAndPassword, signOut } from 'firebase/auth'
import { httpsCallable } from 'firebase/functions'
import AppButton from './components/AppButton.vue'
import FormField from './components/FormField.vue'
import StatusNotice from './components/StatusNotice.vue'
import ReviewQueue from './features/review/ReviewQueue.vue'
import ServiceTowns from './features/service-towns/ServiceTowns.vue'
import PassSettings from './features/pass/PassSettings.vue'
import { firebaseServices } from './services/firebase'

const services = firebaseServices()
const email = ref('')
const password = ref('')
const busy = ref(false)
const checking = ref(true)
const authorized = ref(false)
const error = ref('')
const resetSent = ref(false)
const section = ref<'review' | 'towns' | 'pass'>('review')
let unsubscribe: (() => void) | undefined
let pendingAccessCheck: Promise<void> | undefined

function checkAccess(): Promise<void> {
  if (!services) return Promise.resolve()
  if (pendingAccessCheck) return pendingAccessCheck
  pendingAccessCheck = (async () => {
    busy.value = true
    try {
      const check = httpsCallable(services.functions, 'getStaffAccess')
      const result = await check()
      authorized.value = (result.data as { authorized?: boolean }).authorized === true
      if (!authorized.value) throw new Error('denied')
      error.value = ''
    } catch {
      authorized.value = false
      error.value = 'Staff access is unavailable for this account.'
      password.value = ''
      await signOut(services.auth)
    } finally {
      busy.value = false
      checking.value = false
      pendingAccessCheck = undefined
    }
  })()
  return pendingAccessCheck
}

onMounted(() => {
  if (!services) {
    checking.value = false
    return
  }
  unsubscribe = onAuthStateChanged(services.auth, (user) => {
    if (user) void checkAccess()
    else {
      authorized.value = false
      checking.value = false
    }
  })
})
onUnmounted(() => unsubscribe?.())

async function submit() {
  if (!services || !email.value.trim() || !password.value) return
  busy.value = true
  error.value = ''
  resetSent.value = false
  try {
    await signInWithEmailAndPassword(services.auth, email.value.trim(), password.value)
    await checkAccess()
  } catch {
    error.value = 'Could not sign in. Check your details and try again.'
  } finally {
    password.value = ''
    busy.value = false
  }
}

async function resetPassword() {
  if (!services || !email.value.trim()) {
    error.value = 'Enter your work email first.'
    return
  }
  busy.value = true
  error.value = ''
  try {
    await sendPasswordResetEmail(services.auth, email.value.trim())
    resetSent.value = true
  } catch {
    error.value = 'Could not request a reset email. Try again.'
  } finally {
    busy.value = false
  }
}

async function leave() {
  if (!services) return
  await signOut(services.auth)
  authorized.value = false
}
</script>

<template>
  <main v-if="authorized && services" class="operations">
    <aside class="operations-sidebar">
      <div class="operations-brand"><img src="/brand-emblem.png" alt="" /><span>SafarSaathi</span></div>
      <p class="sidebar-label">OPERATIONS</p>
      <nav aria-label="Operations"><button type="button" :class="{ selected: section === 'review' }" @click="section = 'review'">Review queues</button><span class="muted">Vehicle approvals</span><button type="button" :class="{ selected: section === 'towns' }" @click="section = 'towns'">Service towns</button></nav>
      <nav aria-label="Future operations"><span class="muted">Issues</span><span class="muted">Booking lookup</span><button type="button" :class="{ selected: section === 'pass' }" @click="section = 'pass'">Pass mode</button></nav>
      <AppButton variant="text" @click="leave">Sign out</AppButton>
    </aside>
    <div class="operations-content"><ReviewQueue v-if="section === 'review'" :functions="services.functions" /><ServiceTowns v-else-if="section === 'towns'" :functions="services.functions" /><PassSettings v-else :functions="services.functions" /></div>
  </main>
  <main v-else class="page">
    <aside class="brand">
      <img class="mark" src="/brand-emblem.png" alt="" />
      <p class="eyebrow brand-label">SAFARSAATHI OPERATIONS</p>
      <h1>Travel moves better<br />when trust leads.</h1>
      <p class="brand-copy">A secure workspace for the people keeping every journey clear, safe and dependable.</p>
      <p class="brand-foot">For authorised SafarSaathi staff only</p>
    </aside>

    <section class="entry" aria-labelledby="entry-title">
      <div class="entry-inner">
        <p class="eyebrow">STAFF PORTAL</p>
        <h2 id="entry-title">Welcome back</h2>
        <p class="intro">Sign in with your authorised work account.</p>

        <StatusNotice v-if="!services" tone="error" role="alert">
          Staff sign-in is currently unavailable. Contact your administrator.
        </StatusNotice>
        <StatusNotice v-else-if="checking" tone="info">Checking your staff access…</StatusNotice>

        <form v-else class="form" @submit.prevent="submit">
          <FormField id="email" v-model="email" label="Work email" type="email" autocomplete="username" :disabled="busy" />
          <FormField id="password" v-model="password" label="Password" type="password" autocomplete="current-password" :disabled="busy" />
          <AppButton variant="text" :disabled="busy" @click="resetPassword">Send password reset link</AppButton>
          <StatusNotice v-if="resetSent" tone="success">If this work account exists, a reset email has been requested.</StatusNotice>
          <StatusNotice v-if="error" tone="error" role="alert">{{ error }}</StatusNotice>
          <AppButton type="submit" :disabled="busy || !email.trim() || !password">{{ busy ? 'Checking…' : 'Sign in securely' }}</AppButton>
        </form>

        <p class="security-note">Access is monitored to protect passengers and drivers.</p>
      </div>
    </section>
  </main>
</template>

<style>
:root { font-family: Inter, ui-sans-serif, system-ui, sans-serif; color: #18312f; background: #f7f8f5; font-synthesis: none; --action: #124a46; --on-action: #fff; --ink: #18312f; --surface: #fff; --border: #c8d6d0; --focus: #2d776f; }
* { box-sizing: border-box; }
body { margin: 0; min-width: 320px; }
button, input { font-family: inherit; }
.page { min-height: 100vh; display: grid; grid-template-columns: minmax(380px, 44.44%) minmax(0, 1fr); }
.brand { background: linear-gradient(155deg, #124a46, #0c3432); color: white; min-height: 100vh; padding: 72px clamp(36px, 5vw, 72px) 52px; display: flex; flex-direction: column; }
.mark { width: 104px; height: 104px; object-fit: contain; }
.eyebrow { font-size: 12px; font-weight: 700; letter-spacing: .15em; color: #586c68; margin: 0; }
.brand-label { color: #c8e0d9; margin-top: 34px; }
.brand h1 { font-size: clamp(34px, 3.4vw, 52px); line-height: 1.12; letter-spacing: -.04em; margin: 44px 0 0; max-width: 520px; }
.brand-copy { font-size: 17px; line-height: 1.6; max-width: 460px; margin-top: 54px; color: #e0eee8; }
.brand-foot { font-size: 12px; color: #c8e0d9; margin-top: auto; }
.entry { display: flex; align-items: center; justify-content: center; padding: 72px clamp(24px, 6vw, 120px); }
.entry-inner { width: min(100%, 500px); }
.entry h2 { font-size: clamp(32px, 3vw, 46px); letter-spacing: -.035em; margin: 24px 0 12px; line-height: 1.12; }
.intro { margin: 0 0 48px; color: #586c68; font-size: 16px; }
.form { display: grid; gap: 22px; }
.form .app-button.primary { margin-top: 8px; width: 100%; }
.security-note { margin-top: 100px; color: #586c68; font-size: 12px; }
.operations { min-height: 100vh; background: #f7f8f5; display: grid; grid-template-columns: 244px minmax(0, 1fr); }
.operations-sidebar { min-height: 100vh; padding: 32px; background: #0d3633; color: #e2efeb; display: flex; flex-direction: column; }
.operations-brand { display: flex; align-items: center; gap: 8px; color: #fff; font-size: 23px; }
.operations-brand img { width: 34px; height: 34px; object-fit: contain; }
.sidebar-label { margin: 72px 0 20px; font-size: 12px; letter-spacing: .08em; color: #c8e0d9; }
.operations-sidebar nav { display: grid; gap: 4px; margin-bottom: 28px; color: #e2efeb; font-size: 15px; }
.operations-sidebar nav span,.operations-sidebar nav button { line-height: 1.35; }
.operations-sidebar nav button { text-align:left;border:0;background:transparent;color:inherit;font:inherit;padding:6px 0;cursor:pointer; }
.operations-sidebar nav button:focus-visible { outline:2px solid #e2efeb;outline-offset:2px; }
.operations-sidebar nav .selected { color: #fff; font-weight: 700; }
.operations-sidebar nav .muted { opacity: .55; }
.operations-sidebar .app-button { color: #e2efeb; margin-top: auto; }
.operations-content { padding: 32px clamp(24px, 4vw, 56px); }
@media (max-width: 780px) { .operations { display: block; } .operations-sidebar { min-height: auto; padding: 20px 24px; } .operations-sidebar nav { display:flex;gap:18px;overflow:auto;margin:12px 0; } .sidebar-label,.operations-sidebar nav .muted { display: none; } .operations-sidebar .app-button { margin: 0; } .operations-content { padding: 32px 24px; } }
@media (max-width: 780px) { .page { grid-template-columns: 1fr; } .brand { min-height: auto; padding: 28px 24px; } .mark { width: 64px; height: 64px; } .brand-label { margin-top: 14px; } .brand h1, .brand-copy, .brand-foot { display: none; } .entry { padding: 52px 24px; align-items: flex-start; } .security-note { margin-top: 60px; } }
</style>
