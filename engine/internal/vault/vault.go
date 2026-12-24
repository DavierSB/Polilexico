package vault

import (
	"bytes"
	"compress/gzip"
	"crypto/aes"
	"crypto/cipher"
	"crypto/sha256"
	"errors"
	"io"
	"os"

	"github.com/domino14/word-golib/cache"
)

const Suffix = ".sealed"

var secret string

var ErrNoSecret = errors.New("lexicon sellado sin clave en el binario")

func Open(path string) error {
	sealed, err := os.ReadFile(path + Suffix)
	if errors.Is(err, os.ErrNotExist) {
		return nil
	}
	if err != nil {
		return err
	}
	plain, err := Unseal(sealed)
	if err != nil {
		return err
	}
	cache.Precache(path, plain)
	return nil
}

func Unseal(sealed []byte) ([]byte, error) {
	if secret == "" {
		return nil, ErrNoSecret
	}
	if len(sealed) < aes.BlockSize {
		return nil, errors.New("lexicon sellado corrupto")
	}
	return inflate(decrypt(key(secret), sealed[:aes.BlockSize], sealed[aes.BlockSize:]))
}

func key(s string) []byte {
	sum := sha256.Sum256([]byte(s))
	return sum[:]
}

func decrypt(k, iv, data []byte) []byte {
	block, _ := aes.NewCipher(k)
	out := make([]byte, len(data))
	cipher.NewCTR(block, iv).XORKeyStream(out, data)
	return out
}

func inflate(data []byte) ([]byte, error) {
	r, err := gzip.NewReader(bytes.NewReader(data))
	if err != nil {
		return nil, err
	}
	defer r.Close()
	return io.ReadAll(r)
}
