import { HttpsError, onCall } from 'firebase-functions/v2/https'

const region = 'asia-south1'
const addressTypes = new Set([
  'street_address', 'premise', 'subpremise', 'route', 'intersection',
  'neighborhood', 'sublocality', 'sublocality_level_1', 'locality',
])

type GeocodeResult = { formattedAddress?: string; types?: string[] }

export function shortAddress(results: GeocodeResult[]): string | null {
  const address = results.find((result) =>
    result.types?.some((type) => addressTypes.has(type)) &&
    result.formattedAddress?.trim())
  if (!address?.formattedAddress) return null
  return address.formattedAddress.split(',').map((part) => part.trim())
    .filter(Boolean).slice(0, 2).join(', ') || null
}

export const reverseGeocodeRidePoint = onCall({
  region, secrets: ['GEOCODING_API_KEY'],
}, async (request) => {
  if (!request.auth || request.auth.token.firebase?.sign_in_provider !== 'phone') {
    throw new HttpsError('unauthenticated', 'Sign in to continue.')
  }
  const data = request.data
  if (!data || typeof data !== 'object' || Array.isArray(data) ||
      Object.keys(data).some((key) => !['lat', 'lng', 'language'].includes(key)) ||
      typeof data.lat !== 'number' || !Number.isFinite(data.lat) ||
      data.lat < -90 || data.lat > 90 ||
      typeof data.lng !== 'number' || !Number.isFinite(data.lng) ||
      data.lng < -180 || data.lng > 180 ||
      !['en', 'hi', 'as'].includes(data.language)) {
    throw new HttpsError('invalid-argument', 'Valid location and language are required.')
  }
  const key = process.env.GEOCODING_API_KEY
  if (!key) return { shortAddress: null }
  const url = new URL(`https://geocode.googleapis.com/v4/geocode/location/${data.lat},${data.lng}`)
  // Geocoding does not currently list Assamese; use English rather than losing the address.
  url.searchParams.set('languageCode', data.language === 'as' ? 'en' : data.language)
  try {
    const response = await fetch(url, {
      headers: {
        'X-Goog-Api-Key': key,
        'X-Goog-FieldMask': 'results.formattedAddress,results.types',
      },
      signal: AbortSignal.timeout(5000),
    })
    if (!response.ok) return { shortAddress: null }
    const payload = await response.json() as { results?: GeocodeResult[] }
    return { shortAddress: shortAddress(payload.results ?? []) }
  } catch {
    return { shortAddress: null }
  }
})
