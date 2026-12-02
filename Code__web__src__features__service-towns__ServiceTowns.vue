<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { Functions } from 'firebase/functions'
import AppButton from '../../components/AppButton.vue'
import StatusNotice from '../../components/StatusNotice.vue'
import ServiceTownMap from './ServiceTownMap.vue'
import { listStaffServiceTowns, saveServiceTown, type BoundaryPoint, type ServiceTown } from '../../services/serviceTowns'

const props = defineProps<{ functions: Functions }>()
const towns = ref<ServiceTown[]>([])
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const notice = ref('')
const editing = ref(false)
const townId = ref<string | undefined>()
const expectedVersion = ref<number | undefined>()
const actionId = ref(crypto.randomUUID())
const name = ref('')
const eRickshawEnabled = ref(false)
const carpoolEnabled = ref(false)
const vertices = ref<BoundaryPoint[]>([])
const showCoordinates = ref(false)

const validPoints = computed(() => vertices.value.every((p) => Number.isFinite(p.lat) && Number.isFinite(p.lng) &&
  p.lat >= -90 && p.lat <= 90 && p.lng >= -180 && p.lng <= 180))
const polygon = computed(() => {
  if (!validPoints.value || vertices.value.length < 3) return ''
  const xs = vertices.value.map((p) => p.lng)
  const ys = vertices.value.map((p) => p.lat)
  const minX = Math.min(...xs), maxX = Math.max(...xs), minY = Math.min(...ys), maxY = Math.max(...ys)
  if (minX === maxX || minY === maxY) return ''
  return vertices.value.map((p) => `${10 + (p.lng - minX) / (maxX - minX) * 280},${190 - (p.lat - minY) / (maxY - minY) * 180}`).join(' ')
})

async function refresh() {
  loading.value = true
  error.value = ''
  try { towns.value = await listStaffServiceTowns(props.functions) }
  catch { error.value = 'Could not load service towns. Try again.' }
  finally { loading.value = false }
}
onMounted(() => void refresh())

function openEditor(town?: ServiceTown) {
  notice.value = ''
  error.value = ''
  townId.value = town?.townId
  expectedVersion.value = town?.version
  actionId.value = crypto.randomUUID()
  name.value = town?.name ?? ''
  eRickshawEnabled.value = town?.eRickshawEnabled ?? false
  carpoolEnabled.value = town?.carpoolEnabled ?? false
  vertices.value = town ? town.boundary.vertices.map((p) => ({ ...p })) : []
  showCoordinates.value = false
  editing.value = true
}

function addPoint() {
  const last = vertices.value.at(-1) ?? { lat: 0, lng: 0 }
  vertices.value.push({ ...last })
}

function setPlaceName(selectedName: string) {
  name.value = selectedName
}

async function save() {
  error.value = ''
  if (name.value.trim().length < 2 || !validPoints.value || !polygon.value || vertices.value.length > 60) {
    error.value = 'Enter a town name and a boundary with 3–60 valid, distinct coordinates.'
    return
  }
  saving.value = true
  try {
    await saveServiceTown(props.functions, {
      ...(townId.value ? { townId: townId.value, expectedVersion: expectedVersion.value } : {}),
      name: name.value.trim(), eRickshawEnabled: eRickshawEnabled.value,
      carpoolEnabled: carpoolEnabled.value, boundary: { vertices: vertices.value },
    }, actionId.value)
    editing.value = false
    notice.value = 'Service town saved.'
    await refresh()
  } catch (reason) {
    const message = reason instanceof Error ? reason.message : ''
    error.value = message.includes('aborted') ? 'This town changed. Refresh the list and try again.' :
      message.includes('already-exists') ? 'A town with this name already exists.' :
        message.includes('invalid-argument') ? 'The town boundary is invalid. Check for duplicate or crossing points.' :
          'Could not save the town. Try again.'
  } finally { saving.value = false }
}
</script>

<template>
  <section class="town-page" aria-labelledby="town-title">
    <div class="town-heading">
      <div><p class="kicker">OPERATIONS / SERVICE AREA</p><h1 id="town-title">Service towns</h1>
        <p class="description">Manage where pickups and carpool routes are available.</p></div>
      <AppButton v-if="!editing" @click="openEditor()">Add town</AppButton>
    </div>

    <StatusNotice v-if="notice" tone="success">{{ notice }}</StatusNotice>
    <StatusNotice v-if="error" tone="error" role="alert">{{ error }}</StatusNotice>
    <StatusNotice v-if="loading" tone="info">Loading service towns…</StatusNotice>

    <form v-if="editing" class="town-form" @submit.prevent="save">
      <div class="form-heading"><div><h2>{{ townId ? 'Edit town' : 'Add town' }}</h2>
        <p>Find the town, draw its service area, then choose the services.</p></div>
        <AppButton variant="text" :disabled="saving" @click="editing = false">Cancel</AppButton></div>
      <div class="boundary-heading"><div><h3>Town boundary</h3>
        <p>Search for a town and click points on the map. The selected place locates the map; your points define the actual service area.</p></div></div>
      <ServiceTownMap :vertices="vertices" :disabled="saving" @update:vertices="vertices = $event"
        @place-selected="setPlaceName" @unavailable="showCoordinates = true" />
      <button class="coordinate-toggle" type="button" :aria-expanded="showCoordinates" @click="showCoordinates = !showCoordinates">
        {{ showCoordinates ? 'Hide manual coordinates' : 'Edit coordinates manually' }}
      </button>
      <div v-if="showCoordinates" class="coordinate-editor">
        <div class="boundary-heading"><div><h3>Manual coordinates</h3>
          <p>Fallback for map access and precise adjustments. Enter points in boundary order.</p></div>
          <AppButton variant="text" :disabled="saving || vertices.length >= 60" @click="addPoint">Add point</AppButton></div>
        <div class="boundary-layout">
          <div class="point-list"><div v-for="(point, index) in vertices" :key="index" class="point-row">
            <span class="point-index">{{ index + 1 }}</span>
            <label>Latitude<input v-model.number="point.lat" type="number" step="any" min="-90" max="90" required :disabled="saving" /></label>
            <label>Longitude<input v-model.number="point.lng" type="number" step="any" min="-180" max="180" required :disabled="saving" /></label>
            <button type="button" class="remove-point" :disabled="saving" :aria-label="`Remove point ${index + 1}`" @click="vertices.splice(index, 1)">×</button>
          </div><p v-if="!vertices.length" class="boundary-note">No points yet. Add at least three.</p></div>
          <div class="preview" aria-label="Boundary shape preview"><svg viewBox="0 0 300 200" role="img" aria-label="Town boundary outline">
            <rect width="300" height="200" rx="12" fill="#eef4f0" />
            <path d="M0 50H300M0 100H300M0 150H300M75 0V200M150 0V200M225 0V200" stroke="#d8e6dc" stroke-width="1" />
            <polygon v-if="polygon" :points="polygon" fill="#b7d6c7" fill-opacity=".75" stroke="#18624d" stroke-width="2" />
          </svg><p>{{ polygon ? 'Boundary preview · schematic' : 'Enter distinct coordinates to preview the boundary' }}</p></div>
        </div>
      </div>
      <label class="name-field">Town name
        <input v-model="name" maxlength="80" required :disabled="saving" placeholder="Filled when you select a place" />
        <small>Used in the staff and passenger town lists. You can adjust this name.</small>
      </label>
      <fieldset class="service-options"><legend>Services available</legend>
        <label><input v-model="eRickshawEnabled" type="checkbox" :disabled="saving" /><span><strong>E-rickshaw pickups</strong><small>Allow pickup requests inside this boundary</small></span></label>
        <label><input v-model="carpoolEnabled" type="checkbox" :disabled="saving" /><span><strong>Carpool routes</strong><small>Make this town available for route selection</small></span></label>
      </fieldset>
      <p class="boundary-note">Review the shaded boundary against the intended service area before enabling pickups.</p>
      <div class="form-actions"><AppButton type="submit" :disabled="saving">{{ saving ? 'Saving…' : 'Save town' }}</AppButton></div>
    </form>

    <div v-else-if="!loading" class="town-list">
      <div class="list-intro"><div><h2>Configured towns <span>{{ towns.length }}</span></h2><p>Services stay off until enabled by staff.</p></div><AppButton variant="text" @click="refresh">Refresh list</AppButton></div>
      <div v-if="towns.length === 0" class="empty"><h3>No service towns yet</h3><p>Add the first approved town and its boundary to make services available.</p><AppButton @click="openEditor()">Add town</AppButton></div>
      <div v-else class="table-wrap"><table><thead><tr><th>Town</th><th>E-rickshaw pickups</th><th>Carpool routes</th><th>Updated</th><th><span class="sr-only">Action</span></th></tr></thead>
        <tbody><tr v-for="town in towns" :key="town.townId"><td class="town-name">{{ town.name }}</td>
          <td><span :class="['pill', town.eRickshawEnabled ? 'on' : 'off']">{{ town.eRickshawEnabled ? 'Enabled' : 'Off' }}</span></td>
          <td><span :class="['pill', town.carpoolEnabled ? 'on' : 'off']">{{ town.carpoolEnabled ? 'Enabled' : 'Off' }}</span></td>
          <td>{{ town.updatedAt ? new Date(town.updatedAt).toLocaleDateString('en-IN') : '—' }}</td>
          <td><button class="edit-link" type="button" :aria-label="`Edit ${town.name}`" @click="openEditor(town)">Edit</button></td></tr></tbody></table></div>
    </div>
  </section>
</template>

<style scoped>
.town-page{max-width:1100px;margin:0 auto;display:grid;gap:24px}.town-heading{display:flex;align-items:center;justify-content:space-between;gap:24px}.kicker{font-size:11px;font-weight:700;letter-spacing:.12em;color:#698079;margin:0 0 12px}.town-heading h1{font-size:32px;letter-spacing:-.035em;margin:0 0 8px}.description,.list-intro p,.form-heading p,.boundary-heading p{color:#647771;margin:0;line-height:1.5}.town-list,.town-form{background:white;border:1px solid #dfe9e3;border-radius:18px;padding:28px;box-shadow:0 4px 18px #173e3210}.list-intro{display:flex;align-items:baseline;justify-content:space-between;gap:16px;margin-bottom:22px}.list-intro h2,.form-heading h2{font-size:19px;margin:0}.list-intro h2 span{font-size:13px;color:#547268;background:#e8f1ec;border-radius:100px;padding:4px 9px;margin-left:7px}.empty{text-align:center;padding:76px 20px;background:#f8faf7;border:1px dashed #d2dfd5;border-radius:14px}.empty h3{margin:0 0 8px}.empty p{color:#647771;margin:0 auto 20px;max-width:430px}.table-wrap{overflow:auto}table{width:100%;border-collapse:collapse;text-align:left;min-width:680px}th{color:#71827b;font-size:11px;text-transform:uppercase;letter-spacing:.08em;font-weight:700;padding:14px 12px;border-bottom:1px solid #e5ede7}td{padding:17px 12px;border-bottom:1px solid #edf1ed;color:#566961;font-size:14px}.town-name{font-weight:700;color:#173b34}.pill{font-size:12px;font-weight:700;border-radius:20px;padding:6px 11px}.pill.on{background:#e1f2e7;color:#1b6a42}.pill.off{background:#eef1ee;color:#66736c}.edit-link{color:#17604e;background:none;border:0;font:inherit;font-weight:700;cursor:pointer}.edit-link:focus-visible,.remove-point:focus-visible,input:focus-visible{outline:2px solid #2d776f;outline-offset:2px}.sr-only{position:absolute;width:1px;height:1px;overflow:hidden;clip:rect(0,0,0,0)}.town-form{display:grid;gap:25px;max-width:940px}.form-heading,.boundary-heading{display:flex;justify-content:space-between;align-items:start;gap:16px}.form-heading p{margin-top:6px}.name-field{display:grid;gap:9px;font-size:14px;font-weight:700;max-width:560px}input[type=text],.name-field input,.point-row input{min-height:44px;border:1px solid #cbd9d0;border-radius:10px;padding:9px 12px;font:inherit;color:#19392f;background:#fff;width:100%}.service-options{border:0;padding:0;margin:0;display:grid;gap:12px}.service-options legend{font-size:14px;font-weight:700;margin-bottom:12px}.service-options label{display:flex;align-items:center;gap:14px;padding:15px;border:1px solid #dce7de;border-radius:12px}.service-options input{accent-color:#17604e;width:19px;height:19px}.service-options span{display:grid;gap:3px}.service-options small{font-size:12px;color:#647771}.boundary-heading h3{font-size:16px;margin:0 0 5px}.boundary-layout{display:grid;grid-template-columns:minmax(0,1fr) minmax(220px,300px);gap:22px}.point-list{display:grid;gap:10px;max-height:320px;overflow:auto}.point-row{display:grid;grid-template-columns:24px 1fr 1fr 28px;align-items:end;gap:9px}.point-index{align-self:center;color:#789085;font-size:13px}.point-row label{font-size:12px;font-weight:600;display:grid;gap:5px}.remove-point{border:0;background:none;color:#9a5147;font-size:25px;cursor:pointer;min-height:44px}.remove-point:disabled{opacity:.3;cursor:not-allowed}.preview{border:1px solid #dce7de;border-radius:12px;overflow:hidden;background:#f7faf7;align-self:start}.preview svg{display:block;width:100%}.preview p{font-size:11px;color:#647771;text-align:center;padding:8px;margin:0}.boundary-note{font-size:12px;color:#647771;margin:-8px 0 0}.form-actions{display:flex;justify-content:flex-end}@media(max-width:800px){.town-heading,.list-intro,.form-heading,.boundary-heading{align-items:start;flex-direction:column}.boundary-layout{grid-template-columns:1fr}.town-list,.town-form{padding:20px}.town-heading h1{font-size:28px}}
.coordinate-toggle{justify-self:start;border:0;background:none;color:#17604e;font:inherit;font-size:13px;font-weight:700;cursor:pointer;padding:4px 0}.coordinate-toggle:focus-visible{outline:2px solid #17604e;outline-offset:3px}.coordinate-editor{display:grid;gap:18px;border:1px solid #dce7de;border-radius:12px;background:#f8faf7;padding:20px}.coordinate-editor .boundary-note{margin:0}.name-field small{font-size:12px;font-weight:400;color:#647771}
</style>
