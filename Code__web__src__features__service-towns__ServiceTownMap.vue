<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from 'vue'
import type { BoundaryPoint } from '../../services/serviceTowns'
import { loadGoogleMaps } from '../../services/googleMaps'

const props = defineProps<{ vertices: BoundaryPoint[]; disabled: boolean }>()
const emit = defineEmits<{
  'update:vertices': [value: BoundaryPoint[]]
  'place-selected': [name: string]
  unavailable: []
}>()

const mapElement = ref<HTMLDivElement | null>(null)
const searchElement = ref<HTMLDivElement | null>(null)
const status = ref<'loading' | 'ready' | 'unavailable'>('loading')
const drawing = ref(false)
const hint = ref('Search for a town, then select Draw boundary.')
let map: google.maps.Map | undefined
let polygon: google.maps.Polygon | undefined
let line: google.maps.Polyline | undefined
let firstPoint: google.maps.Circle | undefined
let autocomplete: google.maps.places.PlaceAutocompleteElement | undefined
let mapClick: google.maps.MapsEventListener | undefined
let pathListeners: google.maps.MapsEventListener[] = []
let mounted = true
let authFailed = false
const previousAuthFailure = window.gm_authFailure
const handleAuthFailure = () => {
  authFailed = true
  previousAuthFailure?.()
  if (!mounted) return
  status.value = 'unavailable'
  emit('unavailable')
}

function samePoints(a: BoundaryPoint[], b: BoundaryPoint[]): boolean {
  return a.length === b.length && a.every((point, index) =>
    point.lat === b[index]?.lat && point.lng === b[index]?.lng)
}

function pathPoints(): BoundaryPoint[] {
  return polygon?.getPath().getArray().map((point) => ({
    lat: Number(point.lat().toFixed(7)), lng: Number(point.lng().toFixed(7)),
  })) ?? []
}

function clearShape() {
  pathListeners.forEach((listener) => listener.remove())
  pathListeners = []
  polygon?.setMap(null)
  line?.setMap(null)
  firstPoint?.setMap(null)
  polygon = undefined
  line = undefined
  firstPoint = undefined
}

function renderBoundary() {
  if (!map) return
  if (polygon && props.vertices.length >= 3 && samePoints(pathPoints(), props.vertices)) {
    polygon.setOptions({ editable: !props.disabled && !drawing.value, clickable: !drawing.value })
    return
  }
  clearShape()
  if (props.vertices.length >= 3) {
    polygon = new google.maps.Polygon({
      map, paths: props.vertices, editable: !props.disabled && !drawing.value,
      clickable: !drawing.value, strokeColor: '#17604e', strokeWeight: 3,
      fillColor: '#39a77c', fillOpacity: 0.24,
    })
    const path = polygon.getPath()
    const changed = () => {
      const points = pathPoints()
      if (points.length > 60) {
        hint.value = 'A boundary can have at most 60 points.'
        renderBoundary()
      } else emit('update:vertices', points)
    }
    pathListeners = [path.addListener('insert_at', changed), path.addListener('set_at', changed),
      path.addListener('remove_at', changed)]
  } else if (props.vertices.length > 0) {
    line = new google.maps.Polyline({ map, path: props.vertices, strokeColor: '#17604e', strokeWeight: 3 })
    firstPoint = new google.maps.Circle({ map, center: props.vertices[0]!, radius: 50,
      fillColor: '#17604e', fillOpacity: 1, strokeColor: '#fff', strokeWeight: 2, clickable: false })
  }
  if (autocomplete) autocomplete.disabled = props.vertices.length > 0 || props.disabled
}

function startDrawing() {
  drawing.value = true
  hint.value = 'Click the map to add points. Use Finish boundary after at least three points.'
  renderBoundary()
}

function finishDrawing() {
  if (props.vertices.length < 3) {
    hint.value = 'Add at least three points before finishing.'
    return
  }
  drawing.value = false
  hint.value = 'Drag the handles to refine the boundary. Use Add points to extend it.'
  renderBoundary()
}

function undoPoint() {
  if (!props.vertices.length) return
  emit('update:vertices', props.vertices.slice(0, -1))
  hint.value = 'Last point removed.'
}

function clearBoundary() {
  if (props.vertices.length && !window.confirm('Clear the current boundary? This is not saved until you choose Save town.')) return
  emit('update:vertices', [])
  drawing.value = false
  hint.value = 'Search for a town, then select Draw boundary.'
}

function fitExistingBoundary() {
  if (!map || props.vertices.length === 0) return
  const bounds = new google.maps.LatLngBounds()
  props.vertices.forEach((point) => bounds.extend(point))
  map.fitBounds(bounds, 32)
}

onMounted(async () => {
  const apiKey = import.meta.env.VITE_GOOGLE_MAPS_API_KEY?.trim()
  if (!apiKey) {
    status.value = 'unavailable'
    emit('unavailable')
    return
  }
  window.gm_authFailure = handleAuthFailure
  try {
    await loadGoogleMaps(apiKey)
    await google.maps.importLibrary('maps')
    await google.maps.importLibrary('places')
    if (!mounted || authFailed || !mapElement.value || !searchElement.value) return
    map = new google.maps.Map(mapElement.value, {
      center: { lat: 22.9, lng: 79.0 }, zoom: 5, mapTypeControl: false,
      streetViewControl: false, fullscreenControl: false,
    })
    autocomplete = new google.maps.places.PlaceAutocompleteElement()
    autocomplete.includedRegionCodes = ['in']
    autocomplete.placeholder = 'Search for a town or city in India'
    autocomplete.setAttribute('aria-label', 'Find town or city in India')
    autocomplete.disabled = props.vertices.length > 0 || props.disabled
    searchElement.value.appendChild(autocomplete)
    autocomplete.addEventListener('gmp-select', async (event: Event) => {
      const prediction = (event as google.maps.places.PlacePredictionSelectEvent).placePrediction
      if (!prediction || !map || props.vertices.length > 0) return
      try {
        const place = prediction.toPlace()
        await place.fetchFields({ fields: ['displayName', 'formattedAddress', 'location', 'viewport'] })
        if (!place.location) throw new Error('Place location missing')
        if (place.viewport) map.fitBounds(place.viewport, 32)
        else {
          map.setCenter(place.location)
          map.setZoom(12)
        }
        if (place.displayName) emit('place-selected', place.displayName)
        hint.value = `Map centered on ${place.formattedAddress ?? place.displayName ?? 'the selected place'}. Draw the service boundary yourself.`
      } catch {
        hint.value = 'Could not locate this place. Try another search result.'
      }
    })
    mapClick = map.addListener('click', (event: google.maps.MapMouseEvent) => {
      if (!drawing.value || props.disabled || !event.latLng) return
      if (props.vertices.length >= 60) {
        hint.value = 'A boundary can have at most 60 points.'
        return
      }
      emit('update:vertices', [...props.vertices, {
        lat: Number(event.latLng.lat().toFixed(7)), lng: Number(event.latLng.lng().toFixed(7)),
      }])
    })
    status.value = 'ready'
    renderBoundary()
    fitExistingBoundary()
    if (props.vertices.length > 0) hint.value = 'Drag the handles to refine this boundary.'
  } catch {
    if (!mounted) return
    status.value = 'unavailable'
    emit('unavailable')
  }
})

watch(() => props.vertices, renderBoundary, { deep: true })
watch(() => props.disabled, renderBoundary)
onUnmounted(() => {
  mounted = false
  if (window.gm_authFailure === handleAuthFailure) window.gm_authFailure = previousAuthFailure
  mapClick?.remove()
  clearShape()
  autocomplete?.remove()
})
</script>

<template>
  <section class="map-editor" aria-label="Draw service boundary on a map">
    <div class="search-group" v-show="status === 'ready'">
      <label>Find town or city</label>
      <div ref="searchElement" class="search-host" />
      <p v-if="vertices.length" class="support-text">Clear the boundary before choosing a different city.</p>
    </div>
    <div class="map-frame">
      <div ref="mapElement" class="map-canvas" />
      <div v-if="status !== 'ready'" class="map-state" role="status">
        {{ status === 'loading' ? 'Loading map…' : 'Google Maps is unavailable. Use the manual coordinates below.' }}
      </div>
    </div>
    <template v-if="status === 'ready'">
      <div class="map-actions">
        <button type="button" :disabled="disabled || drawing || vertices.length >= 60" @click="startDrawing">
          {{ vertices.length ? 'Add points' : 'Draw boundary' }}
        </button>
        <button v-if="drawing" type="button" :disabled="disabled || vertices.length < 3" @click="finishDrawing">Finish boundary</button>
        <button type="button" :disabled="disabled || !vertices.length" @click="undoPoint">Undo last point</button>
        <button type="button" :disabled="disabled || !vertices.length" @click="clearBoundary">Clear boundary</button>
      </div>
      <p class="map-hint" role="status">{{ hint }} <span v-if="vertices.length">{{ vertices.length }} point{{ vertices.length === 1 ? '' : 's' }}.</span></p>
    </template>
  </section>
</template>

<style scoped>
.map-editor{display:grid;gap:12px}.search-group{display:grid;gap:8px}.search-group label{font-size:14px;font-weight:700;color:#19392f}.search-host{max-width:560px}.search-host :deep(gmp-place-autocomplete){width:100%;color-scheme:light}.support-text{font-size:12px;color:#647771;margin:0}.map-frame{position:relative;border:1px solid #cbd9d0;border-radius:14px;overflow:hidden;background:#eef4f0}.map-canvas{height:420px;width:100%}.map-state{position:absolute;inset:0;display:grid;place-items:center;padding:30px;text-align:center;color:#526761;background:#eef4f0}.map-actions{display:flex;flex-wrap:wrap;gap:8px}.map-actions button{border:1px solid #b9d0c3;border-radius:9px;background:#fff;color:#17604e;min-height:40px;padding:8px 13px;font:inherit;font-size:13px;font-weight:700;cursor:pointer}.map-actions button:first-child,.map-actions button:nth-child(2){background:#17604e;color:#fff;border-color:#17604e}.map-actions button:disabled{opacity:.45;cursor:not-allowed}.map-actions button:focus-visible{outline:2px solid #17604e;outline-offset:2px}.map-hint{font-size:13px;color:#526761;margin:0;line-height:1.5}@media(max-width:650px){.map-canvas{height:360px}}
</style>
