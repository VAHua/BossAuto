#pragma once

#include "common.hpp"

namespace lsplant::art::jit {
class JitCodeCache {
    CREATE_MEM_FUNC_SYMBOL_ENTRY(void, MoveObsoleteMethod, JitCodeCache *thiz,
                                 ArtMethod *old_method, ArtMethod *new_method) {
        if (MoveObsoleteMethodSym) [[likely]] {
            MoveObsoleteMethodSym(thiz, old_method, new_method);
        } else {
            // fallback to set data
            new_method->SetData(old_method->GetData());
            old_method->SetData(nullptr);
        }
    }

    static void MoveObsoleteMethods(JitCodeCache *thiz) {
        auto movements = GetJitMovements();
        LOGD("Before jit cache gc, moving %zu hooked methods", movements.size());
        for (auto [target, backup] : movements) {
            MoveObsoleteMethod(thiz, target, backup);
        }
    }

    CREATE_MEM_HOOK_STUB_ENTRY("_ZN3art3jit12JitCodeCache19GarbageCollectCacheEPNS_6ThreadE", void,
                               GarbageCollectCache, (JitCodeCache * thiz, Thread *self), {
                                   MoveObsoleteMethods(thiz);
                                   backup(thiz, self);
                               });

    // Android 16+ 可能将 GarbageCollectCache 改名为 DoCollection
    CREATE_MEM_HOOK_STUB_ENTRY("_ZN3art3jit12JitCodeCache12DoCollectionEPNS_6ThreadE", void,
                               DoCollection, (JitCodeCache * thiz, Thread *self), {
                                   MoveObsoleteMethods(thiz);
                                   backup(thiz, self);
                               });

public:
    static bool Init(const HookHandler &handler) {
        auto sdk_int = GetAndroidApiLevel();
        if (sdk_int >= __ANDROID_API_O__) [[likely]] {
            if (!RETRIEVE_MEM_FUNC_SYMBOL(
                    MoveObsoleteMethod,
                    "_ZN3art3jit12JitCodeCache18MoveObsoleteMethodEPNS_9ArtMethodES3_"))
                [[unlikely]] {
                if (sdk_int >= kSdkAndroid16) {
                    LOGW("optional hook group [MoveObsoleteMethod] is unavailable on sdk_int=%d, "
                         "continue without it",
                         sdk_int);
                } else {
                    LOGE("required hook group [MoveObsoleteMethod] is unavailable on sdk_int=%d",
                         sdk_int);
                    return false;
                }
            }
        }
        if (sdk_int >= __ANDROID_API_N__) [[likely]] {
            if (!HookSyms(handler, GarbageCollectCache, DoCollection)) [[unlikely]] {
                if (sdk_int >= kSdkAndroid16) {
                    LOGW("optional hook group [GarbageCollectCache/DoCollection] is unavailable "
                         "on sdk_int=%d, continue without it",
                         sdk_int);
                } else {
                    LOGE("required hook group [GarbageCollectCache/DoCollection] is unavailable "
                         "on sdk_int=%d",
                         sdk_int);
                    return false;
                }
            }
        }
        return true;
    }
};
}  // namespace lsplant::art::jit
