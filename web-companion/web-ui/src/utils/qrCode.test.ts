import { describe, expect, it } from 'vitest'
import { encodeQrMatrix, qrMatrixToSvgPath } from './qrCode'

describe('qrCode offline encoder', () => {
  it('encodes pairing URIs with valid finder patterns and SVG path', () => {
    const uri =
      'vittify://web-pair?v=1&id=11111111-2222-3333-4444-555555555555&k=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA&fp=BBBBBBBBBBBBBBBBBBBBBB'
    const matrix = encodeQrMatrix(uri)

    expect(matrix.version).toBeGreaterThanOrEqual(6)
    expect(matrix.size).toBe(17 + matrix.version * 4)

    // Verify top-left 7x7 finder pattern outer ring and center 3x3
    for (let i = 0; i < 7; i++) {
      expect(matrix.modules[i]).toBe(1) // top edge
      expect(matrix.modules[6 * matrix.size + i]).toBe(1) // bottom edge
      expect(matrix.modules[i * matrix.size]).toBe(1) // left edge
      expect(matrix.modules[i * matrix.size + 6]).toBe(1) // right edge
    }
    expect(matrix.modules[3 * matrix.size + 3]).toBe(1) // center

    // Dark module at (8, size - 8)
    expect(matrix.modules[(matrix.size - 8) * matrix.size + 8]).toBe(1)

    const path = qrMatrixToSvgPath(matrix)
    expect(path.length).toBeGreaterThan(200)
    expect(path.startsWith('M0 0h1v1h-1z')).toBe(true)
  })
})
