#ifndef DESKPOD_COMPAT_QEMU_H
#define DESKPOD_COMPAT_QEMU_H

#include <jni.h>

typedef struct sdl_res_t {
	int width;
	int height;
} sdl_res_t;

void Android_JNI_SetVMResolution(int width, int height);

#endif
