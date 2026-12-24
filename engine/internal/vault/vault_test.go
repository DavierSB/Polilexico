package vault

import (
	"bytes"
	"crypto/rand"
	"os"
	"os/exec"
	"path/filepath"
	"testing"

	"github.com/domino14/word-golib/cache"
)

func TestScriptSealsWhatVaultOpens(t *testing.T) {
	dir := t.TempDir()
	plain := randomBytes(t, 100_000)
	path := filepath.Join(dir, "lex.kwg")
	sealWithScript(t, dir, plain, path)
	if err := Open(path); err != nil {
		t.Fatal(err)
	}
	assertCached(t, path, plain)
}

func TestMissingSealedFileIsIgnored(t *testing.T) {
	if err := Open(filepath.Join(t.TempDir(), "nada.kwg")); err != nil {
		t.Fatal(err)
	}
}

func TestWrongSecretFails(t *testing.T) {
	dir := t.TempDir()
	path := filepath.Join(dir, "lex.kwg")
	sealWithScript(t, dir, randomBytes(t, 1000), path)
	secret = "otra"
	if _, err := Unseal(readFile(t, path+Suffix)); err == nil {
		t.Fatal("descifró con una clave equivocada")
	}
}

func sealWithScript(t *testing.T, dir string, plain []byte, path string) {
	t.Helper()
	keyFile := filepath.Join(dir, "lexicon.key")
	writeFile(t, path, plain)
	cmd := exec.Command("../../../tools/lexicon_seal.sh", "seal", path, path+Suffix)
	cmd.Env = append(os.Environ(), "LEXICON_KEY_FILE="+keyFile)
	if out, err := cmd.CombinedOutput(); err != nil {
		t.Fatalf("%v: %s", err, out)
	}
	os.Remove(path)
	secret = string(bytes.TrimSpace(readFile(t, keyFile)))
}

func assertCached(t *testing.T, path string, plain []byte) {
	t.Helper()
	r, _, err := cache.Open(path)
	if err != nil {
		t.Fatal(err)
	}
	got := new(bytes.Buffer)
	got.ReadFrom(r)
	if !bytes.Equal(got.Bytes(), plain) {
		t.Fatal("el contenido descifrado no coincide")
	}
}

func randomBytes(t *testing.T, n int) []byte {
	b := make([]byte, n)
	rand.Read(b)
	return b
}

func writeFile(t *testing.T, path string, data []byte) {
	if err := os.WriteFile(path, data, 0o644); err != nil {
		t.Fatal(err)
	}
}

func readFile(t *testing.T, path string) []byte {
	data, err := os.ReadFile(path)
	if err != nil {
		t.Fatal(err)
	}
	return data
}
