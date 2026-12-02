import assert from 'node:assert/strict'
import { test } from 'node:test'
import { rideRequestPushData } from '../lib/driverPush.js'

test('ride request push contains only routing data and expires with the request', () => {
  const now = 1_800_000_000_000
  const push = rideRequestPushData('request_123', 'driver_456', now + 45_000, now)
  assert.deepEqual(push, {
    ttl: 45_000,
    data: { type: 'ride_request', requestId: 'request_123', driverId: 'driver_456',
      acceptBy: String(now + 45_000) },
  })
  assert.equal(rideRequestPushData('request_123', 'driver_456', now, now), null)
  assert.equal(rideRequestPushData('request_123', 'driver_456', now - 1, now), null)
})
