import { httpsCallable, type Functions } from 'firebase/functions'

export interface PassConfiguration {
  mode: 'free' | 'paid'
  version: number
  paidActivationApproved: boolean
  package: { priceMinor: number; currency: string; durationSeconds: number;
    enabled: boolean; version: number } | null
}

export async function getStaffPassConfiguration(functions: Functions): Promise<PassConfiguration> {
  const callable = httpsCallable<undefined, PassConfiguration>(functions, 'getStaffPassConfiguration')
  return (await callable()).data
}
