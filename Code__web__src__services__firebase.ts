import { getApp, getApps, initializeApp, type FirebaseApp } from 'firebase/app'
import { connectAuthEmulator, getAuth, type Auth } from 'firebase/auth'
import { connectFunctionsEmulator, getFunctions, type Functions } from 'firebase/functions'

export interface FirebaseServices {
  auth: Auth
  functions: Functions
}

let services: FirebaseServices | null | undefined

export function firebaseServices(): FirebaseServices | null {
  if (services !== undefined) return services
  const config = {
    apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
    authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN,
    projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID,
    appId: import.meta.env.VITE_FIREBASE_APP_ID,
  }
  if (Object.values(config).some((value) => !value)) {
    services = null
    return services
  }
  const app: FirebaseApp = getApps().length ? getApp() : initializeApp(config)
  const auth = getAuth(app)
  const functions = getFunctions(app, 'asia-south1')
  if (import.meta.env.VITE_USE_FIREBASE_EMULATORS === 'true') {
    connectAuthEmulator(auth, 'http://127.0.0.1:9099', { disableWarnings: true })
    connectFunctionsEmulator(functions, '127.0.0.1', 5001)
  }
  services = { auth, functions }
  return services
}
