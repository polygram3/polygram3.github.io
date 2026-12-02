<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import type { Functions } from 'firebase/functions'
import AppButton from '../../components/AppButton.vue'
import StatusNotice from '../../components/StatusNotice.vue'
import { approveDriverReview, approveRenewal, getDriverReview, getEvidencePreview,
  rejectReview, reopenApplication, requestCorrection,
  type DriverReview, type ReviewEvidence } from '../../services/driverApplications'

const props = defineProps<{ functions: Functions; driverId: string }>()
const emit = defineEmits<{ back: []; updated: [] }>()
const review = ref<DriverReview | null>(null)
const scope = ref<'person' | 'vehicle'>('person')
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const note = ref('')
const capacity = ref('')
const selectedVehicleId = ref('')
const selectedEvidenceId = ref('')
const selectedVehicle = computed(() => review.value?.vehicles.find((item) => item.vehicleId === selectedVehicleId.value) ?? null)
const visibleEvidence = computed(() => review.value?.evidence.filter((item) => scope.value === 'person'
  ? item.subjectId === review.value?.driverId && !['rc', 'ownerAuthorization'].includes(item.kind)
  : [selectedVehicle.value?.evidenceSubjectId, selectedVehicle.value?.vehicleId].includes(item.subjectId) &&
    ['rc', 'ownerAuthorization'].includes(item.kind)) ?? [])
const preview = ref<{ label: string; url: string; isPdf: boolean } | null>(null)
const previewBusy = ref(false)
const labels: Record<string, string> = {
  profilePhoto: 'Profile photo', licenceFront: 'Licence front', licenceBack: 'Licence back',
  maskedAadhaar: 'Masked Aadhaar', rc: 'RC document', ownerAuthorization: 'Owner authorization',
}
const vehicleLabels: Record<string, string> = {
  bike: 'Bike', car: 'Car', eRickshaw: 'E-rickshaw',
}

function closePreview() {
  if (preview.value) URL.revokeObjectURL(preview.value.url)
  preview.value = null
}
onUnmounted(closePreview)

async function load() {
  loading.value = true
  error.value = ''
  closePreview()
  try {
    review.value = await getDriverReview(props.functions, props.driverId)
    if (!review.value.vehicles.some((item) => item.vehicleId === selectedVehicleId.value)) {
      selectedVehicleId.value = review.value.vehicle?.vehicleId ?? ''
    }
    capacity.value = selectedVehicle.value?.capacity?.toString() ?? ''
    selectedEvidenceId.value = ''
  } catch {
    error.value = 'Could not load this review. Check access and try again.'
  } finally {
    loading.value = false
  }
}

async function openEvidence(item: ReviewEvidence) {
  previewBusy.value = true
  closePreview()
  error.value = ''
  try {
    const file = await getEvidencePreview(props.functions, props.driverId, item.evidenceId)
    if (!['image/jpeg', 'image/png', 'application/pdf'].includes(file.contentType)) throw new Error('format')
    const bytes = Uint8Array.from(atob(file.base64), (character) => character.charCodeAt(0))
    preview.value = { label: labels[item.kind] ?? item.kind,
      url: URL.createObjectURL(new Blob([bytes], { type: file.contentType })),
      isPdf: file.contentType === 'application/pdf' }
  } catch (cause) {
    const code = (cause as { code?: unknown })?.code
    error.value = code === 'functions/not-found' ? 'The uploaded file is missing from private storage. Request a replacement from the applicant.'
      : code === 'functions/unavailable' ? 'Private document storage is unavailable. Retry later or ask an administrator to check Storage.'
        : code === 'functions/permission-denied' ? 'Your staff access to this document is unavailable.'
          : 'Could not open this document. Try again.'
  } finally {
    previewBusy.value = false
  }
}

async function approve() {
  if (!review.value) return
  saving.value = true
  error.value = ''
  try {
    const passengerCapacity = scope.value === 'vehicle' ? Number(capacity.value) : undefined
    await approveDriverReview(props.functions, scope.value, review.value.driverId,
      review.value.revision, note.value.trim(), passengerCapacity, selectedVehicleId.value)
    note.value = ''
    closePreview()
    await load()
    emit('updated')
  } catch {
    error.value = 'Could not save this decision. Refresh the review and try again.'
  } finally {
    saving.value = false
  }
}

async function decide(action: 'correction' | 'reject' | 'reopen' | 'photo' | 'licence' | 'rc') {
  if (!review.value) return
  if (['correction', 'reject', 'reopen'].includes(action) && note.value.trim().length < 8) {
    error.value = 'Enter a reason of at least 8 characters.'
    return
  }
  if (action === 'correction' && !selectedEvidenceId.value) {
    error.value = 'Select the document that needs correction.'
    return
  }
  saving.value = true
  error.value = ''
  try {
    if (action === 'correction') await requestCorrection(props.functions, review.value.driverId,
      selectedEvidenceId.value, review.value.revision, note.value.trim())
    else if (action === 'reject') await rejectReview(props.functions, review.value.driverId,
      scope.value, review.value.revision, note.value.trim(), selectedVehicleId.value)
    else if (action === 'reopen') await reopenApplication(props.functions, review.value.driverId,
      review.value.revision, note.value.trim())
    else await approveRenewal(props.functions, review.value.driverId, action,
      review.value.revision, note.value.trim(), selectedVehicleId.value)
    note.value = ''
    closePreview()
    await load()
    emit('updated')
  } catch {
    error.value = 'Could not save this decision. Refresh the review and try again.'
  } finally {
    saving.value = false
  }
}

onMounted(() => void load())
</script>

<template>
  <section class="review-detail" aria-labelledby="review-title">
    <AppButton variant="text" @click="emit('back')">← Review queues</AppButton>
    <StatusNotice v-if="loading" tone="info">Loading review…</StatusNotice>
    <template v-else-if="review">
      <h2 id="review-title">{{ scope === 'person' ? 'Driver evidence review' : 'Vehicle & owner review' }}</h2>
      <p class="review-meta">{{ review.displayName ?? review.driverId }} · {{ review.status }} · Revision {{ review.revision }}</p>
      <StatusNotice v-if="review.rejectionReason" tone="error">Decision reason: {{ review.rejectionReason }}</StatusNotice>
      <div class="tabs" role="tablist" aria-label="Review scope">
        <button role="tab" :aria-selected="scope === 'person'" :class="{ active: scope === 'person' }" @click="scope = 'person'; closePreview()">Person review</button>
        <button role="tab" :aria-selected="scope === 'vehicle'" :class="{ active: scope === 'vehicle' }" @click="scope = 'vehicle'; closePreview()">Vehicle review</button>
      </div>
      <StatusNotice v-if="error" tone="error" role="alert">{{ error }}</StatusNotice>
      <div class="review-columns">
        <div class="panel evidence-panel">
          <p class="panel-label">EVIDENCE & REVISIONS</p>
          <template v-if="scope === 'person'">
            <div class="detail-row"><small>Applicant</small><strong>{{ review.displayName ?? review.driverId }}</strong><span>Person status: {{ review.personStatus }}</span></div>
            <div class="detail-row"><small>Driving licence</small><strong>{{ visibleEvidence.some((item) => item.kind === 'licenceFront') && visibleEvidence.some((item) => item.kind === 'licenceBack') ? 'Front and back on file' : 'Evidence missing' }}</strong><span>Expires {{ review.licenceExpiry ?? '—' }}</span></div>
            <div class="detail-row"><small>Masked Aadhaar</small><strong>{{ visibleEvidence.some((item) => item.kind === 'maskedAadhaar') ? 'Manual check required' : 'Evidence missing' }}</strong></div>
          </template>
          <template v-else-if="selectedVehicle">
            <label>Vehicle under review
              <select v-model="selectedVehicleId" @change="capacity = selectedVehicle?.capacity?.toString() ?? ''; selectedEvidenceId = ''; closePreview()">
                <option v-for="item in review.vehicles" :key="item.vehicleId" :value="item.vehicleId">{{ item.registrationNumber }} · {{ item.status }}</option>
              </select>
            </label>
            <div class="detail-row"><small>Registration</small><strong>{{ selectedVehicle.registrationNumber }}</strong><span>{{ vehicleLabels[selectedVehicle.type] ?? selectedVehicle.type }}</span></div>
            <div class="detail-row"><small>Owner</small><strong>{{ selectedVehicle.claimedOwner }}</strong><span>Registered owner: {{ selectedVehicle.registeredOwner }}</span></div>
            <div class="detail-row"><small>Vehicle relation</small><strong>{{ selectedVehicle.status }}</strong><span>RC expiry {{ selectedVehicle.rcExpiry ?? '—' }} · {{ selectedVehicle.ownerAuthorizationRequired ? 'Owner authorization required' : 'Applicant and owner match' }}</span></div>
          </template>
          <div class="evidence-list">
            <p v-if="visibleEvidence.length === 0" class="empty-evidence">No uploaded documents are available for this review scope.</p>
            <button v-for="item in visibleEvidence"
              :key="item.evidenceId" :disabled="previewBusy" :aria-label="`Open ${labels[item.kind] ?? item.kind}`" @click="openEvidence(item)">
              <span>{{ labels[item.kind] ?? item.kind }}</span><small>{{ item.reviewStatus }} · View document</small>
              <small v-if="item.reviewerReason">{{ item.reviewerReason }}</small>
            </button>
          </div>
        </div>
        <div class="panel decision-panel">
          <p class="panel-label">REVIEW DECISION</p>
          <p>Decision scope: {{ scope === 'person' ? 'person approval' : 'driver and vehicle relation' }}</p>
          <p>Private document views are logged to the staff audit trail.</p>
          <p>Missing evidence blocks approval. Correction targets one document.</p>
          <div class="decision-fields">
            <label v-if="scope === 'vehicle'">Passenger capacity · driver excluded
              <input v-model="capacity" type="number" min="1" max="8" inputmode="numeric" :disabled="saving || selectedVehicle?.status !== 'pending'" />
            </label>
            <label>Document for correction
              <select v-model="selectedEvidenceId" :disabled="saving"><option value="">Select document</option>
                <option v-for="item in visibleEvidence" :key="item.evidenceId" :value="item.evidenceId">{{ labels[item.kind] ?? item.kind }} · {{ item.reviewStatus }}</option>
              </select>
            </label>
            <label>Decision reason or review note
              <textarea v-model="note" rows="3" maxlength="500" placeholder="Reason required for correction, rejection or reopen" :disabled="saving" />
            </label>
          </div>
        </div>
      </div>
      <div class="decision-actions">
        <AppButton :disabled="saving || (scope === 'person' ? review.personStatus !== 'pending' : selectedVehicle?.status !== 'pending') || (scope === 'vehicle' && !(Number(capacity) >= 1 && Number(capacity) <= 8 && Number.isInteger(Number(capacity))))" @click="approve">
          {{ saving ? 'Saving…' : scope === 'person' ? 'Approve person' : 'Approve vehicle' }}
        </AppButton>
        <AppButton v-if="review.status !== 'rejected'" variant="text" :disabled="saving || !selectedEvidenceId" @click="decide('correction')">Request correction</AppButton>
        <AppButton v-if="review.status !== 'rejected' && (scope === 'person' ? ['pending', 'needsCorrection'].includes(review.personStatus) : ['pending', 'needsCorrection'].includes(selectedVehicle?.status ?? ''))" variant="text" :disabled="saving" @click="decide('reject')">Reject {{ scope }}</AppButton>
        <AppButton v-if="review.status === 'rejected'" :disabled="saving" @click="decide('reopen')">Reopen application</AppButton>
        <AppButton v-if="scope === 'person' && review.status === 'approved' && review.proposedLicenceExpiry" variant="text" :disabled="saving" @click="decide('licence')">Approve licence renewal</AppButton>
        <AppButton v-if="scope === 'person' && review.status === 'approved' && visibleEvidence.some((item) => item.kind === 'profilePhoto' && item.reviewStatus === 'pending')" variant="text" :disabled="saving" @click="decide('photo')">Approve photo update</AppButton>
        <AppButton v-if="scope === 'vehicle' && selectedVehicle?.proposedRcExpiry" variant="text" :disabled="saving" @click="decide('rc')">Approve RC renewal</AppButton>
      </div>
      <div v-if="preview" class="preview-overlay" role="dialog" aria-modal="true" :aria-label="preview.label">
        <div class="preview-card"><div class="preview-heading"><strong>{{ preview.label }}</strong><div><a :href="preview.url" target="_blank" rel="noopener">Open in new tab</a><button @click="closePreview" aria-label="Close preview">×</button></div></div>
          <iframe v-if="preview.isPdf" :src="preview.url" :title="preview.label" />
          <img v-else :src="preview.url" :alt="preview.label" />
        </div>
      </div>
    </template>
    <StatusNotice v-else-if="error" tone="error" role="alert">{{ error }}</StatusNotice>
  </section>
</template>

<style scoped>
.review-detail { width: min(100%, 1100px); margin: 0 auto; }
h2 { font-size: clamp(32px, 3vw, 42px); font-weight: 500; letter-spacing: -.035em; margin: 8px 0 42px; }
.review-meta { color: #586c68; margin: 0 0 28px; }
.tabs { display: flex; gap: 20px; border-bottom: 1px solid #d4ded8; margin-bottom: 22px; }
.tabs button { border: 0; background: none; color: #586c68; padding: 12px 2px; cursor: pointer; font: inherit; }
.tabs button.active { color: #124a46; font-weight: 700; border-bottom: 3px solid #124a46; }
.review-columns { display: grid; grid-template-columns: 1fr 1fr; gap: 24px; }
.panel { background: #fff; border-radius: 18px; min-height: 480px; padding: 28px 30px; }
.panel-label { font-size: 12px; color: #124a46; letter-spacing: .05em; margin: 0 0 32px; }
.detail-row { display: grid; gap: 6px; border-bottom: 1px solid #d4ded8; padding: 12px 0; max-width: 320px; }
.detail-row small, .detail-row span { color: #586c68; font-size: 12px; }
.detail-row strong { font-size: 16px; }
.evidence-list { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 24px; }
.evidence-list button { min-width: 110px; min-height: 78px; display: grid; text-align: left; gap: 8px; border: 0; border-radius: 12px; padding: 12px; background: #e8f0ed; color: #124a46; cursor: pointer; }
.evidence-list small { color: #586c68; text-transform: capitalize; }
.empty-evidence { color: #586c68; font-size: 14px; }
.decision-panel { display: flex; flex-direction: column; }
.decision-panel > p:not(.panel-label) { margin: 0 0 8px; font-size: 14px; }
.decision-fields { margin-top: auto; display: grid; gap: 18px; }
label { display: grid; gap: 8px; font-size: 14px; font-weight: 600; }
input, textarea, select { width: 100%; border: 1px solid #c8d6d0; border-radius: 12px; background: #fff; color: #18312f; padding: 14px 16px; font: inherit; }
.decision-actions { display: flex; align-items: center; gap: 22px; margin-top: 38px; justify-content: flex-end; }
.preview-overlay { position: fixed; inset: 0; z-index: 10; background: #0a2523db; display: grid; place-items: center; padding: 24px; }
.preview-card { width: min(900px, 100%); height: min(90vh, 850px); background: #fff; border-radius: 16px; display: flex; flex-direction: column; padding: 16px; }
.preview-heading { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.preview-heading button { border: 0; background: none; font-size: 28px; cursor: pointer; }
.preview-heading > div { display: flex; align-items: center; gap: 18px; }
.preview-heading a { color: #124a46; font-size: 14px; }
.preview-card img, .preview-card iframe { flex: 1; min-height: 0; width: 100%; object-fit: contain; border: 0; }
@media (max-width: 900px) { .review-columns { grid-template-columns: 1fr; } .panel { min-height: auto; } .decision-fields { margin-top: 36px; } }
@media (max-width: 600px) { .decision-actions { flex-direction: column; align-items: stretch; } }
</style>
