let loading: Promise<void> | undefined

declare global {
  interface Window {
    __safarSaathiMapsReady?: () => void
    gm_authFailure?: () => void
  }
}

export function loadGoogleMaps(apiKey: string): Promise<void> {
  if (typeof google !== 'undefined') return Promise.resolve()
  if (loading) return loading

  loading = new Promise<void>((resolve, reject) => {
    const script = document.createElement('script')
    let finished = false
    const finish = (error?: Error) => {
      if (finished) return
      finished = true
      window.clearTimeout(timeout)
      delete window.__safarSaathiMapsReady
      if (error) {
        script.remove()
        reject(error)
      } else resolve()
    }
    const timeout = window.setTimeout(() => finish(new Error('Google Maps did not load.')), 20000)
    window.__safarSaathiMapsReady = () => {
      if (typeof google !== 'undefined') finish()
      else finish(new Error('Google Maps is unavailable.'))
    }
    script.async = true
    script.onerror = () => finish(new Error('Google Maps could not be loaded.'))
    script.src = `https://maps.googleapis.com/maps/api/js?key=${encodeURIComponent(apiKey)}&v=weekly&loading=async&callback=__safarSaathiMapsReady`
    document.head.appendChild(script)
  }).catch((error: unknown) => {
    loading = undefined
    throw error
  })

  return loading
}
