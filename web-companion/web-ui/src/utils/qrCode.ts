/**
 * Zero-dependency ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Level M, Versions 1-10)
 * so the Web Companion login page renders QR codes completely offline with zero network calls.
 */

interface VersionSpec {
  version: number
  size: number
  dataCodewords: number
  ecPerBlock: number
  group1Blocks: number
  group1Data: number
  group2Blocks: number
  group2Data: number
  remainderBits: number
  alignmentCenters: readonly number[]
}

const VERSION_SPECS_M: readonly VersionSpec[] = [
  { version: 1, size: 21, dataCodewords: 16, ecPerBlock: 10, group1Blocks: 1, group1Data: 16, group2Blocks: 0, group2Data: 0, remainderBits: 0, alignmentCenters: [] },
  { version: 2, size: 25, dataCodewords: 28, ecPerBlock: 16, group1Blocks: 1, group1Data: 28, group2Blocks: 0, group2Data: 0, remainderBits: 7, alignmentCenters: [6, 18] },
  { version: 3, size: 29, dataCodewords: 44, ecPerBlock: 26, group1Blocks: 1, group1Data: 44, group2Blocks: 0, group2Data: 0, remainderBits: 7, alignmentCenters: [6, 22] },
  { version: 4, size: 33, dataCodewords: 64, ecPerBlock: 18, group1Blocks: 2, group1Data: 32, group2Blocks: 0, group2Data: 0, remainderBits: 7, alignmentCenters: [6, 26] },
  { version: 5, size: 37, dataCodewords: 86, ecPerBlock: 24, group1Blocks: 2, group1Data: 43, group2Blocks: 0, group2Data: 0, remainderBits: 7, alignmentCenters: [6, 30] },
  { version: 6, size: 41, dataCodewords: 108, ecPerBlock: 16, group1Blocks: 4, group1Data: 27, group2Blocks: 0, group2Data: 0, remainderBits: 7, alignmentCenters: [6, 34] },
  { version: 7, size: 45, dataCodewords: 124, ecPerBlock: 18, group1Blocks: 4, group1Data: 31, group2Blocks: 0, group2Data: 0, remainderBits: 0, alignmentCenters: [6, 22, 38] },
  { version: 8, size: 49, dataCodewords: 154, ecPerBlock: 22, group1Blocks: 2, group1Data: 38, group2Blocks: 2, group2Data: 39, remainderBits: 0, alignmentCenters: [6, 24, 42] },
  { version: 9, size: 53, dataCodewords: 182, ecPerBlock: 22, group1Blocks: 3, group1Data: 36, group2Blocks: 2, group2Data: 37, remainderBits: 0, alignmentCenters: [6, 26, 46] },
  { version: 10, size: 57, dataCodewords: 216, ecPerBlock: 26, group1Blocks: 4, group1Data: 43, group2Blocks: 1, group2Data: 44, remainderBits: 0, alignmentCenters: [6, 28, 50] },
]

// GF(256) with primitive polynomial 0x11D
const GF_EXP = new Uint8Array(512)
const GF_LOG = new Uint8Array(256)
{
  let x = 1
  for (let i = 0; i < 255; i++) {
    GF_EXP[i] = x
    GF_LOG[x] = i
    x <<= 1
    if (x & 0x100) x ^= 0x11d
  }
  for (let i = 255; i < 512; i++) {
    GF_EXP[i] = GF_EXP[i - 255]
  }
}

function gfMul(a: number, b: number): number {
  if (a === 0 || b === 0) return 0
  return GF_EXP[GF_LOG[a] + GF_LOG[b]]
}

function rsGeneratorPoly(degree: number): Uint8Array {
  let poly = new Uint8Array([1])
  for (let i = 0; i < degree; i++) {
    const next = new Uint8Array(poly.length + 1)
    const root = GF_EXP[i]
    for (let j = 0; j < poly.length; j++) {
      next[j] ^= poly[j]
      next[j + 1] ^= gfMul(poly[j], root)
    }
    poly = next
  }
  return poly
}

function rsComputeRemainder(data: Uint8Array, ecCount: number): Uint8Array {
  const gen = rsGeneratorPoly(ecCount)
  const buf = new Uint8Array(data.length + ecCount)
  buf.set(data, 0)
  for (let i = 0; i < data.length; i++) {
    const factor = buf[i]
    if (factor !== 0) {
      for (let j = 0; j < gen.length; j++) {
        buf[i + j] ^= gfMul(gen[j], factor)
      }
    }
  }
  return buf.slice(data.length)
}

function appendBits(bits: number[], value: number, bitLength: number): void {
  for (let i = bitLength - 1; i >= 0; i--) {
    bits.push((value >>> i) & 1)
  }
}

function pickVersion(byteLength: number): VersionSpec {
  for (const spec of VERSION_SPECS_M) {
    const countBits = spec.version >= 10 ? 16 : 8
    const headerBits = 4 + countBits
    const totalDataBits = spec.dataCodewords * 8
    if (headerBits + byteLength * 8 <= totalDataBits) {
      return spec
    }
  }
  throw new Error('QR payload exceeds supported version capacity.')
}

function encodeDataCodewords(bytes: Uint8Array, spec: VersionSpec): Uint8Array {
  const bits: number[] = []
  const countBits = spec.version >= 10 ? 16 : 8

  appendBits(bits, 0b0100, 4) // Byte mode
  appendBits(bits, bytes.length, countBits)
  for (let i = 0; i < bytes.length; i++) {
    appendBits(bits, bytes[i], 8)
  }

  const maxBits = spec.dataCodewords * 8
  const terminatorLen = Math.min(4, maxBits - bits.length)
  appendBits(bits, 0, terminatorLen)

  while (bits.length % 8 !== 0) {
    bits.push(0)
  }

  const codewords = new Uint8Array(spec.dataCodewords)
  let byteIdx = 0
  for (let i = 0; i < bits.length; i += 8) {
    let b = 0
    for (let j = 0; j < 8; j++) {
      b = (b << 1) | bits[i + j]
    }
    codewords[byteIdx++] = b
  }

  const pads = [0xec, 0x11]
  let padIdx = 0
  while (byteIdx < spec.dataCodewords) {
    codewords[byteIdx++] = pads[padIdx++ % 2]
  }
  return codewords
}

function interleaveCodewords(dataCodewords: Uint8Array, spec: VersionSpec): number[] {
  const dataBlocks: Uint8Array[] = []
  const ecBlocks: Uint8Array[] = []
  let offset = 0

  for (let i = 0; i < spec.group1Blocks; i++) {
    const block = dataCodewords.slice(offset, offset + spec.group1Data)
    offset += spec.group1Data
    dataBlocks.push(block)
    ecBlocks.push(rsComputeRemainder(block, spec.ecPerBlock))
  }
  for (let i = 0; i < spec.group2Blocks; i++) {
    const block = dataCodewords.slice(offset, offset + spec.group2Data)
    offset += spec.group2Data
    dataBlocks.push(block)
    ecBlocks.push(rsComputeRemainder(block, spec.ecPerBlock))
  }

  const interleavedBytes: number[] = []
  const maxDataLen = Math.max(spec.group1Data, spec.group2Data)
  for (let col = 0; col < maxDataLen; col++) {
    for (const block of dataBlocks) {
      if (col < block.length) interleavedBytes.push(block[col])
    }
  }
  for (let col = 0; col < spec.ecPerBlock; col++) {
    for (const block of ecBlocks) {
      interleavedBytes.push(block[col])
    }
  }

  const bits: number[] = []
  for (const b of interleavedBytes) {
    appendBits(bits, b, 8)
  }
  for (let i = 0; i < spec.remainderBits; i++) {
    bits.push(0)
  }
  return bits
}

function createEmptyGrid(size: number): { modules: Uint8Array; isFunction: Uint8Array } {
  return {
    modules: new Uint8Array(size * size),
    isFunction: new Uint8Array(size * size),
  }
}

function setFunctionModule(
  modules: Uint8Array,
  isFunction: Uint8Array,
  size: number,
  x: number,
  y: number,
  dark: boolean,
): void {
  const idx = y * size + x
  modules[idx] = dark ? 1 : 0
  isFunction[idx] = 1
}

function drawFinderPattern(
  modules: Uint8Array,
  isFunction: Uint8Array,
  size: number,
  cx: number,
  cy: number,
): void {
  for (let dy = -4; dy <= 4; dy++) {
    for (let dx = -4; dx <= 4; dx++) {
      const x = cx + dx
      const y = cy + dy
      if (x < 0 || x >= size || y < 0 || y >= size) continue
      const dist = Math.max(Math.abs(dx), Math.abs(dy))
      const dark = dist !== 2 && dist !== 4
      setFunctionModule(modules, isFunction, size, x, y, dark)
    }
  }
}

function drawAlignmentPattern(
  modules: Uint8Array,
  isFunction: Uint8Array,
  size: number,
  cx: number,
  cy: number,
): void {
  for (let dy = -2; dy <= 2; dy++) {
    for (let dx = -2; dx <= 2; dx++) {
      const dist = Math.max(Math.abs(dx), Math.abs(dy))
      setFunctionModule(modules, isFunction, size, cx + dx, cy + dy, dist !== 1)
    }
  }
}

function computeFormatBits(mask: number): number {
  // Error Correction Level M = 0b00
  const data = (0b00 << 3) | (mask & 7)
  let rem = data << 10
  const gen = 0x537
  for (let bit = 14; bit >= 10; bit--) {
    if ((rem >>> bit) & 1) {
      rem ^= gen << (bit - 10)
    }
  }
  return ((data << 10) | rem) ^ 0x5412
}

function computeVersionBits(version: number): number {
  let rem = version << 12
  const gen = 0x1f25
  for (let bit = 17; bit >= 12; bit--) {
    if ((rem >>> bit) & 1) {
      rem ^= gen << (bit - 12)
    }
  }
  return (version << 12) | rem
}

function drawFormatBits(
  modules: Uint8Array,
  isFunction: Uint8Array,
  size: number,
  mask: number,
): void {
  const bits = computeFormatBits(mask)
  for (let i = 0; i <= 5; i++) {
    setFunctionModule(modules, isFunction, size, 8, i, ((bits >>> i) & 1) === 1)
  }
  setFunctionModule(modules, isFunction, size, 8, 7, ((bits >>> 6) & 1) === 1)
  setFunctionModule(modules, isFunction, size, 8, 8, ((bits >>> 7) & 1) === 1)
  setFunctionModule(modules, isFunction, size, 7, 8, ((bits >>> 8) & 1) === 1)
  for (let i = 9; i < 15; i++) {
    setFunctionModule(modules, isFunction, size, 14 - i, 8, ((bits >>> i) & 1) === 1)
  }

  for (let i = 0; i < 8; i++) {
    setFunctionModule(modules, isFunction, size, size - 1 - i, 8, ((bits >>> i) & 1) === 1)
  }
  for (let i = 8; i < 15; i++) {
    setFunctionModule(modules, isFunction, size, 8, size - 15 + i, ((bits >>> i) & 1) === 1)
  }
  setFunctionModule(modules, isFunction, size, 8, size - 8, true)
}

function drawVersionBits(
  modules: Uint8Array,
  isFunction: Uint8Array,
  size: number,
  version: number,
): void {
  if (version < 7) return
  const bits = computeVersionBits(version)
  for (let i = 0; i < 18; i++) {
    const dark = ((bits >>> i) & 1) === 1
    const a = size - 11 + (i % 3)
    const b = Math.floor(i / 3)
    setFunctionModule(modules, isFunction, size, a, b, dark)
    setFunctionModule(modules, isFunction, size, b, a, dark)
  }
}

function drawFunctionPatterns(
  modules: Uint8Array,
  isFunction: Uint8Array,
  spec: VersionSpec,
): void {
  const size = spec.size

  for (let i = 0; i < size; i++) {
    setFunctionModule(modules, isFunction, size, 6, i, i % 2 === 0)
    setFunctionModule(modules, isFunction, size, i, 6, i % 2 === 0)
  }

  drawFinderPattern(modules, isFunction, size, 3, 3)
  drawFinderPattern(modules, isFunction, size, size - 4, 3)
  drawFinderPattern(modules, isFunction, size, 3, size - 4)

  const centers = spec.alignmentCenters
  for (let i = 0; i < centers.length; i++) {
    for (let j = 0; j < centers.length; j++) {
      const skipTopLeft = i === 0 && j === 0
      const skipTopRight = i === 0 && j === centers.length - 1
      const skipBottomLeft = i === centers.length - 1 && j === 0
      if (!skipTopLeft && !skipTopRight && !skipBottomLeft) {
        drawAlignmentPattern(modules, isFunction, size, centers[j], centers[i])
      }
    }
  }

  drawFormatBits(modules, isFunction, size, 0)
  drawVersionBits(modules, isFunction, size, spec.version)
}

function placeDataBits(
  modules: Uint8Array,
  isFunction: Uint8Array,
  size: number,
  allBits: number[],
): void {
  let bitIndex = 0
  for (let right = size - 1; right >= 1; right -= 2) {
    if (right === 6) right = 5
    for (let vert = 0; vert < size; vert++) {
      for (let j = 0; j < 2; j++) {
        const x = right - j
        const upward = ((right + 1) & 2) === 0
        const y = upward ? size - 1 - vert : vert
        const idx = y * size + x
        if (isFunction[idx] === 0 && bitIndex < allBits.length) {
          modules[idx] = allBits[bitIndex++]
        }
      }
    }
  }
}

function maskPredicate(mask: number, x: number, y: number): boolean {
  switch (mask) {
    case 0:
      return (x + y) % 2 === 0
    case 1:
      return y % 2 === 0
    case 2:
      return x % 3 === 0
    case 3:
      return (x + y) % 3 === 0
    case 4:
      return (Math.floor(y / 2) + Math.floor(x / 3)) % 2 === 0
    case 5:
      return ((x * y) % 2) + ((x * y) % 3) === 0
    case 6:
      return (((x * y) % 2) + ((x * y) % 3)) % 2 === 0
    case 7:
      return (((x + y) % 2) + ((x * y) % 3)) % 2 === 0
    default:
      return false
  }
}

function applyMask(
  modules: Uint8Array,
  isFunction: Uint8Array,
  size: number,
  mask: number,
): void {
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      const idx = y * size + x
      if (isFunction[idx] === 0 && maskPredicate(mask, x, y)) {
        modules[idx] ^= 1
      }
    }
  }
}

function penaltyScore(modules: Uint8Array, size: number): number {
  let score = 0

  // Rule 1: adjacent modules in row/col with same color
  for (let y = 0; y < size; y++) {
    let runColor = modules[y * size]
    let runLen = 1
    for (let x = 1; x < size; x++) {
      const c = modules[y * size + x]
      if (c === runColor) {
        runLen++
        if (runLen === 5) score += 3
        else if (runLen > 5) score += 1
      } else {
        runColor = c
        runLen = 1
      }
    }
  }
  for (let x = 0; x < size; x++) {
    let runColor = modules[x]
    let runLen = 1
    for (let y = 1; y < size; y++) {
      const c = modules[y * size + x]
      if (c === runColor) {
        runLen++
        if (runLen === 5) score += 3
        else if (runLen > 5) score += 1
      } else {
        runColor = c
        runLen = 1
      }
    }
  }

  // Rule 2: 2x2 blocks of same color
  for (let y = 0; y < size - 1; y++) {
    for (let x = 0; x < size - 1; x++) {
      const c = modules[y * size + x]
      if (
        c === modules[y * size + x + 1] &&
        c === modules[(y + 1) * size + x] &&
        c === modules[(y + 1) * size + x + 1]
      ) {
        score += 3
      }
    }
  }

  // Rule 3: finder-like 1:1:3:1:1 patterns with 4-module white border
  const matchFinderLike = (seq: number[]): number => {
    let hits = 0
    for (let i = 0; i <= seq.length - 11; i++) {
      const p1 =
        seq[i] === 1 && seq[i + 1] === 0 && seq[i + 2] === 1 && seq[i + 3] === 1 && seq[i + 4] === 1 &&
        seq[i + 5] === 0 && seq[i + 6] === 1 && seq[i + 7] === 0 && seq[i + 8] === 0 && seq[i + 9] === 0 && seq[i + 10] === 0
      const p2 =
        seq[i] === 0 && seq[i + 1] === 0 && seq[i + 2] === 0 && seq[i + 3] === 0 && seq[i + 4] === 1 &&
        seq[i + 5] === 0 && seq[i + 6] === 1 && seq[i + 7] === 1 && seq[i + 8] === 1 && seq[i + 9] === 0 && seq[i + 10] === 1
      if (p1 || p2) hits++
    }
    return hits * 40
  }
  for (let y = 0; y < size; y++) {
    const row = new Array<number>(size)
    for (let x = 0; x < size; x++) row[x] = modules[y * size + x]
    score += matchFinderLike(row)
  }
  for (let x = 0; x < size; x++) {
    const col = new Array<number>(size)
    for (let y = 0; y < size; y++) col[y] = modules[y * size + x]
    score += matchFinderLike(col)
  }

  // Rule 4: dark module balance
  let darkCount = 0
  for (let i = 0; i < modules.length; i++) darkCount += modules[i]
  const total = size * size
  const pctDeviation = Math.abs((darkCount * 100) / total - 50)
  score += Math.floor(pctDeviation / 5) * 10

  return score
}

export interface QrMatrix {
  version: number
  size: number
  modules: Uint8Array
}

export function encodeQrMatrix(text: string): QrMatrix {
  const bytes = new TextEncoder().encode(text)
  const spec = pickVersion(bytes.length)
  const dataCodewords = encodeDataCodewords(bytes, spec)
  const allBits = interleaveCodewords(dataCodewords, spec)

  const { modules, isFunction } = createEmptyGrid(spec.size)
  drawFunctionPatterns(modules, isFunction, spec)
  placeDataBits(modules, isFunction, spec.size, allBits)

  let bestMask = 0
  let bestScore = Number.POSITIVE_INFINITY
  for (let mask = 0; mask < 8; mask++) {
    applyMask(modules, isFunction, spec.size, mask)
    drawFormatBits(modules, isFunction, spec.size, mask)
    const s = penaltyScore(modules, spec.size)
    if (s < bestScore) {
      bestScore = s
      bestMask = mask
    }
    applyMask(modules, isFunction, spec.size, mask)
  }

  applyMask(modules, isFunction, spec.size, bestMask)
  drawFormatBits(modules, isFunction, spec.size, bestMask)

  return {
    version: spec.version,
    size: spec.size,
    modules,
  }
}

export function qrMatrixToSvgPath(matrix: QrMatrix): string {
  const parts: string[] = []
  for (let y = 0; y < matrix.size; y++) {
    for (let x = 0; x < matrix.size; x++) {
      if (matrix.modules[y * matrix.size + x] === 1) {
        parts.push(`M${x} ${y}h1v1h-1z`)
      }
    }
  }
  return parts.join('')
}
