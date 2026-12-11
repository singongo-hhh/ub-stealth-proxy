package tray

import (
	"encoding/binary"
	"testing"
)

func TestIconBytesValidICO(t *testing.T) {
	ico := IconBytes()
	if len(ico) != 1150 {
		t.Fatalf("expected 1150-byte 16x16 32bpp ICO, got %d bytes", len(ico))
	}
	if ico[0] != 0x00 || ico[1] != 0x00 || ico[2] != 0x01 || ico[3] != 0x00 || ico[4] != 0x01 || ico[5] != 0x00 {
		t.Fatalf("invalid ICONDIR header: %v", ico[:6])
	}
	if ico[6] != 16 || ico[7] != 16 {
		t.Fatalf("expected 16x16 icon dimensions, got %dx%d", ico[6], ico[7])
	}
	if got := binary.LittleEndian.Uint32(ico[14:18]); got != 1128 {
		t.Fatalf("expected BytesInRes=1128, got %d", got)
	}
	if got := binary.LittleEndian.Uint32(ico[18:22]); got != 22 {
		t.Fatalf("expected ImageOffset=22, got %d", got)
	}
}
