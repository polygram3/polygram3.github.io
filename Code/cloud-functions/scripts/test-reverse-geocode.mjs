import assert from 'node:assert/strict'
import { createRequire } from 'node:module'

const require = createRequire(import.meta.url)
const { shortAddress } = require('../lib/reverseGeocode.js')

assert.equal(shortAddress([
  { formattedAddress: '12 Market Road, Guwahati, Assam, India', types: ['street_address'] },
]), '12 Market Road, Guwahati')
assert.equal(shortAddress([
  { formattedAddress: 'Guwahati, Assam, India', types: ['locality'] },
]), 'Guwahati, Assam')
assert.equal(shortAddress([
  { formattedAddress: 'Assam, India', types: ['administrative_area_level_1'] },
]), null)
assert.equal(shortAddress([]), null)
console.log('Reverse geocoding address formatting passed')
