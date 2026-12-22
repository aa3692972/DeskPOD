#ifndef DESKPOD_COMPAT_H
#define DESKPOD_COMPAT_H

#include <jni.h>
#include <pthread.h>

extern JavaVM *jvm;
extern jobject jobj;
extern jclass jcls;
extern pthread_mutex_t fd_lock;
extern const char * storage_base_dir;
extern const char * deskpod_base_dir;

void set_jni(JNIEnv* env, jobject obj1, jclass jclass1, const char * storage_dir, const char * deskpod_dir);
void * valloc (size_t size);

#ifndef __ANDROID_HAVE_STRCHRNUL__
const char* strchrnul(const char* s, int c);
#endif


#endif
