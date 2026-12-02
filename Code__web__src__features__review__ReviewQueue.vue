<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { Functions } from 'firebase/functions'
import AppButton from '../../components/AppButton.vue'
import StatusNotice from '../../components/StatusNotice.vue'
import ReviewDetail from './ReviewDetail.vue'
import { listDriverApplications, type DriverApplicationSummary } from '../../services/driverApplications'

const props = defineProps<{ functions: Functions }>()
const applications = ref<DriverApplicationSummary[]>([])
const busy = ref(false)
const error = ref('')
const selectedDriverId = ref<string | null>(null)
const pendingCount = computed(() => applications.value.filter((item) => item.status === 'pending' || item.status === 'needsCorrection').length)
const draftCount = computed(() => applications.value.filter((item) => item.status === 'draft' || item.status === 'reopened').length)
const vehicleCount = computed(() => applications.value.filter((item) => item.vehicleDraftStatus === 'pending').length)

async function refresh() {
  busy.value = true
  error.value = ''
  try {
    applications.value = await listDriverApplications(props.functions)
  } catch {
    error.value = 'Could not load driver applications. Try again.'
  } finally {
    busy.value = false
  }
}

onMounted(() => void refresh())
</script>

<template>
  <ReviewDetail v-if="selectedDriverId" :functions="functions" :driver-id="selectedDriverId"
    @back="selectedDriverId = null" @updated="refresh" />
  <section v-else class="queue" aria-labelledby="queue-title">
    <div class="queue-heading">
      <div>
        <h2 id="queue-title">Review and issue queues</h2>
        <p class="queue-intro">Driver applications · most recently updated first</p>
      </div>
      <AppButton variant="text" :disabled="busy" @click="refresh">Refresh</AppButton>
    </div>
    <p class="queue-eyebrow">OPERATIONS OVERVIEW</p>
    <div class="overview">
      <div><span>PENDING DRIVER REVIEWS</span><strong>{{ pendingCount }}</strong><small>Submitted applications</small></div>
      <div><span>DRIVER DRAFTS</span><strong>{{ draftCount }}</strong><small>Saved, not submitted</small></div>
      <div><span>ADDITIONAL VEHICLE REVIEWS</span><strong>{{ vehicleCount }}</strong><small>Awaiting a staff decision</small></div>
    </div>
    <p class="queue-eyebrow">APPLICATION INTAKE</p>
    <StatusNotice v-if="busy" tone="info">Loading applications…</StatusNotice>
    <StatusNotice v-else-if="error" tone="error" role="alert">{{ error }}</StatusNotice>
    <StatusNotice v-else-if="applications.length === 0" tone="info">No driver applications yet.</StatusNotice>
    <div v-else class="table-wrap">
      <table>
        <thead><tr><th scope="col">Application</th><th scope="col">Status</th><th scope="col">Revision</th></tr></thead>
        <tbody>
          <tr v-for="application in applications" :key="application.driverId">
            <td>
              <button v-if="application.status !== 'draft'" class="open-review" @click="selectedDriverId = application.driverId">
                {{ application.displayName ?? application.driverId }}
              </button>
              <span v-else>{{ application.displayName ?? application.driverId }}</span>
              <small class="id">{{ application.driverId }}</small>
            </td>
            <td><span class="status" :class="application.status">{{ application.status === 'needsCorrection' ? 'Needs correction' : application.status }}</span><small v-if="application.vehicleDraftStatus === 'pending'">Additional vehicle pending</small></td>
            <td>{{ application.revision }}</td>
          </tr>
        </tbody>
      </table>
      <p class="queue-note">Drafts are saved work and cannot be opened for review. Submitted applications have separate person and vehicle approval checks.</p>
    </div>
  </section>
</template>

<style scoped>
.queue { width: min(100%, 1080px); margin: 0 auto; }
.queue-heading { display: flex; justify-content: space-between; align-items: end; gap: 24px; margin-bottom: 46px; }
.queue-eyebrow { color: #48766d; font-size: 12px; font-weight: 700; letter-spacing: .15em; margin: 0; }
h2 { font-size: clamp(32px, 3vw, 42px); font-weight: 500; letter-spacing: -.035em; margin: 0 0 44px; }
.queue-intro { color: #586c68; margin: 0; }
.overview { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 20px; margin: 18px 0 32px; }
.overview > div { min-height: 128px; background: #fff; border-radius: 16px; padding: 22px 24px; display: grid; grid-template-columns: auto 1fr; align-items: end; column-gap: 20px; }
.overview span { grid-column: 1 / -1; align-self: start; font-size: 11px; color: #586c68; font-weight: 700; }
.overview strong { font-size: 32px; font-weight: 600; }
.overview small { color: #586c68; font-size: 12px; align-self: center; }
.table-wrap { background: #fff; border: 1px solid #d4ded8; border-radius: 18px; overflow: auto; }
table { border-collapse: collapse; width: 100%; text-align: left; }
th, td { padding: 18px 22px; border-bottom: 1px solid #e9efeb; }
th { font-size: 12px; text-transform: uppercase; letter-spacing: .1em; color: #586c68; }
tr:last-child td { border-bottom: 0; }
.id { font-family: ui-monospace, SFMono-Regular, monospace; font-size: 13px; overflow-wrap: anywhere; }
.id { display: block; color: #586c68; margin-top: 4px; font-size: 11px; }
.open-review { border: 0; background: none; color: #124a46; padding: 0; font: inherit; font-weight: 700; cursor: pointer; text-align: left; }
.open-review:hover { text-decoration: underline; }
.status { display: inline-block; padding: 6px 10px; background: #eaf4ef; border-radius: 8px; text-transform: capitalize; font-size: 13px; font-weight: 600; }
.status.draft { background: #eef1ef; color: #526761; }
.status.needsCorrection, .status.rejected { background: #fff0d8; color: #86550d; }
.queue-note { color: #586c68; font-size: 13px; padding: 0 22px 18px; }
@media (max-width: 850px) { .overview { grid-template-columns: 1fr; } }
@media (max-width: 600px) { .queue-heading { align-items: start; flex-direction: column; } h2 { margin-bottom: 12px; } th, td { padding: 14px; } }
</style>
