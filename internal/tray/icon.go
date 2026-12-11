package tray

import "encoding/binary"

// IconBytes returns a valid 16x16 32-bit BGRA Windows .ico byte slice
// (UB navy-blue badge with gold center accent) for the system tray.
func IconBytes() []byte {
	const (
		w          = 16
		h          = 16
		headerSize = 6 + 16 + 40
		xorSize    = w * h * 4
		andSize    = h * 4 // 16 rows padded to 4-byte DWORD boundary
	)

	buf := make([]byte, headerSize+xorSize+andSize)

	// ICONDIR (6 bytes)
	binary.LittleEndian.PutUint16(buf[0:2], 0) // Reserved
	binary.LittleEndian.PutUint16(buf[2:4], 1) // Type: 1 = ICO
	binary.LittleEndian.PutUint16(buf[4:6], 1) // Count: 1 image

	// ICONDIRENTRY (16 bytes)
	buf[6] = w
	buf[7] = h
	buf[8] = 0                                                // ColorCount
	buf[9] = 0                                                // Reserved
	binary.LittleEndian.PutUint16(buf[10:12], 1)              // Planes
	binary.LittleEndian.PutUint16(buf[12:14], 32)             // BitCount (BGRA)
	binary.LittleEndian.PutUint32(buf[14:18], 40+xorSize+andSize) // BytesInRes
	binary.LittleEndian.PutUint32(buf[18:22], 22)             // ImageOffset

	// BITMAPINFOHEADER (40 bytes)
	binary.LittleEndian.PutUint32(buf[22:26], 40)      // biSize
	binary.LittleEndian.PutUint32(buf[26:30], w)       // biWidth
	binary.LittleEndian.PutUint32(buf[30:34], h*2)     // biHeight (XOR + AND)
	binary.LittleEndian.PutUint16(buf[34:36], 1)       // biPlanes
	binary.LittleEndian.PutUint16(buf[36:38], 32)      // biBitCount
	binary.LittleEndian.PutUint32(buf[38:42], 0)       // biCompression = BI_RGB
	binary.LittleEndian.PutUint32(buf[42:46], xorSize) // biSizeImage

	// Pixel data (16x16 BGRA, bottom-up)
	pixels := buf[headerSize : headerSize+xorSize]
	for y := 0; y < h; y++ {
		for x := 0; x < w; x++ {
			dx := x - 7
			if x > 7 {
				dx = x - 8
			}
			dy := y - 7
			if y > 7 {
				dy = y - 8
			}
			dist := dx*dx + dy*dy

			// Transparent corners, UB navy (#003366) circle, gold (#FFD700) center diamond.
			var b, g, r, a byte
			switch {
			case dist > 56:
				a = 0
			case dx+dy <= 3:
				// Gold (#FFD700) -> BGRA
				b, g, r, a = 0x00, 0xD7, 0xFF, 0xFF
			case dist >= 44:
				// Subtle light border (#1D63B8)
				b, g, r, a = 0xB8, 0x63, 0x1D, 0xFF
			default:
				// UB Navy (#003366)
				b, g, r, a = 0x66, 0x33, 0x00, 0xFF
			}

			row := (h - 1 - y)
			off := (row*w + x) * 4
			pixels[off+0] = b
			pixels[off+1] = g
			pixels[off+2] = r
			pixels[off+3] = a
		}
	}

	return buf
}
