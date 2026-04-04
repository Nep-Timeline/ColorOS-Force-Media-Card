package nep.timeline.show_media;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class HookInit implements IXposedHookLoadPackage {
    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam packageParam) {
        ClassLoader classLoader = packageParam.classLoader;
        if ("com.android.systemui".equals(packageParam.packageName)) {
            XposedHelpers.findAndHookMethod("com.oplus.systemui.statusbar.notification.customcard.OplusCustomRowControllerManager", classLoader, "setMediaControllerVisibility", boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    param.args[0] = true;
                }
            });

            XposedHelpers.findAndHookMethod("com.oplus.systemui.media.seedling.OplusMediaSeedlingController$mCallback$1", classLoader, "onKeyguardShowingChanged", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    param.setResult(null);
                    Object seedling = XposedHelpers.callMethod(XposedHelpers.getObjectField(XposedHelpers.getObjectField(param.thisObject, "this$0"), "mediaSeedling"), "get");
                    XposedHelpers.setBooleanField(seedling, "isShowKeyguard", true);
                    XposedHelpers.setBooleanField(seedling, "isOccluded", true);
                    XposedHelpers.callStaticMethod(seedling.getClass(), "postSeedlingsUpdate$default", seedling, "setKeyguardShowingChanged isShowKeyguard", 7);
                }
            });
        }
    }
}
