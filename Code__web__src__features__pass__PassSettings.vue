<script setup lang="ts">
import { onMounted, ref } from 'vue'
import type { Functions } from 'firebase/functions'
import AppButton from '../../components/AppButton.vue'
import StatusNotice from '../../components/StatusNotice.vue'
import { getStaffPassConfiguration, type PassConfiguration } from '../../services/passConfiguration'

const props = defineProps<{ functions: Functions }>()
const configuration = ref<PassConfiguration | null>(null)
const loading = ref(true)
const error = ref('')
async function refresh() {
  loading.value = true
  error.value = ''
  try { configuration.value = await getStaffPassConfiguration(props.functions) }
  catch { error.value = 'Could not load the pass policy. Try again.' }
  finally { loading.value = false }
}
onMounted(() => void refresh())
const duration = (seconds: number) => `${Math.round(seconds / 3600)} hours`
</script>

<template>
  <section class="pass-page" aria-labelledby="pass-title">
    <div class="heading"><div><p class="crumb">SETTINGS · DRIVER ACCESS</p><h1 id="pass-title">Pass mode &amp; package</h1></div><AppButton variant="text" @click="refresh">Refresh</AppButton></div>
    <StatusNotice v-if="error" tone="error" role="alert">{{ error }}</StatusNotice>
    <StatusNotice v-if="loading" tone="info">Loading pass policy…</StatusNotice>
    <template v-else-if="configuration">
      <div class="hero"><p>PASS POLICY / LAUNCH CONFIGURATION</p><h2>{{ configuration.mode === 'free' ? 'Free pass mode is active' : 'Paid pass mode is active' }}</h2>
        <span>Changes to this setting require an authorized, audited release path.</span></div>
      <div class="grid"><div class="panel"><p class="label">CURRENT MODE</p><h3>{{ configuration.mode === 'free' ? 'Free pass' : 'Paid pass' }}</h3>
        <p>Eligible drivers receive one continuous shared pass. Issued passes keep their recorded expiry.</p>
        <StatusNotice v-if="!configuration.paidActivationApproved" tone="info">Paid activation awaits written checkout-route approval.</StatusNotice>
        <button type="button" disabled class="inactive">Activate Paid</button></div>
        <div class="panel"><p class="label">PAID PACKAGE · TEST CATALOGUE</p>
          <h3 v-if="configuration.package">{{ (configuration.package.priceMinor / 100).toLocaleString('en-IN', { style: 'currency', currency: configuration.package.currency }) }} / {{ duration(configuration.package.durationSeconds) }}</h3>
          <h3 v-else>No package configured</h3>
          <p>One package can cover both services. Current Free access does not charge drivers.</p>
          <p class="quiet">Package editing and checkout will be added with the gated paid branch.</p></div></div>
      <div class="history"><h3>Policy status</h3><p>Version {{ configuration.version }} · {{ configuration.mode === 'free' ? 'Free launch mode' : 'Paid mode' }}. Production Paid activation is unavailable in this build.</p></div>
    </template>
  </section>
</template>

<style scoped>
.pass-page{max-width:1100px;margin:0 auto;display:grid;gap:24px}.heading{display:flex;align-items:center;justify-content:space-between}.crumb,.label{font-size:11px;font-weight:700;letter-spacing:.1em;color:#41766a;margin:0 0 12px}.heading h1{margin:0;font-size:32px;letter-spacing:-.03em}.hero,.panel,.history{background:#fff;border:1px solid #dce8df;border-radius:17px;padding:28px}.hero p{font-size:11px;font-weight:700;color:#41766a;margin:0 0 10px}.hero h2{font-size:23px;margin:0 0 7px}.hero span,.panel p,.history p{color:#667972;font-size:14px;line-height:1.5}.grid{display:grid;grid-template-columns:1fr 1fr;gap:18px}.panel h3{font-size:21px;margin:0 0 10px}.panel .quiet{font-size:12px}.inactive{margin-top:18px;min-width:150px;border:0;border-radius:10px;padding:13px 20px;background:#d5dfd9;color:#6d8075;font-weight:700;cursor:not-allowed}.history{background:#edf4ee}.history h3{margin:0 0 6px;font-size:16px}.history p{margin:0}@media(max-width:760px){.grid{grid-template-columns:1fr}.heading h1{font-size:27px}.hero,.panel,.history{padding:20px}}
</style>
