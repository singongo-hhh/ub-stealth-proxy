//go:build android

package main

/*
#include <jni.h>
#include <stdlib.h>

static inline const char* jstring_to_utf8(JNIEnv* env, jstring s) {
	if (s == NULL) {
		return NULL;
	}
	return (*env)->GetStringUTFChars(env, s, NULL);
}

static inline void release_utf8(JNIEnv* env, jstring s, const char* cstr) {
	if (s != NULL && cstr != NULL) {
		(*env)->ReleaseStringUTFChars(env, s, cstr);
	}
}

static inline jstring utf8_to_jstring(JNIEnv* env, const char* cstr) {
	if (cstr == NULL) {
		return (*env)->NewStringUTF(env, "");
	}
	return (*env)->NewStringUTF(env, cstr);
}
*/
import "C"

import (
	"sync"
	"unsafe"

	"github.com/singongo-hhh/ub-stealth-proxy/internal/tunnel"
)

var (
	jniMu  sync.Mutex
	jniTun *tunnel.Manager
)

func main() {}

//export Java_id_ac_ub_stealthproxy_TunnelManager_nativeStartTunnel
func Java_id_ac_ub_stealthproxy_TunnelManager_nativeStartTunnel(
	env *C.JNIEnv,
	thiz C.jobject,
	jConfPath C.jstring,
	jListenAddr C.jstring,
) C.jstring {
	cConf := C.jstring_to_utf8(env, jConfPath)
	var confPath string
	if cConf != nil {
		confPath = C.GoString(cConf)
		C.release_utf8(env, jConfPath, cConf)
	}

	cListen := C.jstring_to_utf8(env, jListenAddr)
	var listenAddr string
	if cListen != nil {
		listenAddr = C.GoString(cListen)
		C.release_utf8(env, jListenAddr, cListen)
	}

	jniMu.Lock()
	defer jniMu.Unlock()

	if jniTun != nil {
		jniTun.Stop()
		jniTun = nil
	}

	tun := tunnel.NewManager("")
	if err := tun.StartHTTP(confPath, listenAddr); err != nil {
		cErr := C.CString(err.Error())
		defer C.free(unsafe.Pointer(cErr))
		return C.utf8_to_jstring(env, cErr)
	}

	jniTun = tun
	cEmpty := C.CString("")
	defer C.free(unsafe.Pointer(cEmpty))
	return C.utf8_to_jstring(env, cEmpty)
}

//export Java_id_ac_ub_stealthproxy_TunnelManager_nativeStopTunnel
func Java_id_ac_ub_stealthproxy_TunnelManager_nativeStopTunnel(
	env *C.JNIEnv,
	thiz C.jobject,
) {
	jniMu.Lock()
	defer jniMu.Unlock()

	if jniTun != nil {
		jniTun.Stop()
		jniTun = nil
	}
}
