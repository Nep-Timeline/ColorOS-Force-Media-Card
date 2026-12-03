package nep.timeline.show_media;

import android.view.View;

import java.util.List;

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
                   // param.args[0] = true;
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    List<?> customList = (List<?>) XposedHelpers.getObjectField(param.thisObject, "customList");

                    Object targetController = null;
                    for (Object controller : customList) {
                        Object entry = XposedHelpers.callMethod(controller, "getEntry");
                        if (entry == null)
                            continue;
                        String serviceId = String.valueOf(XposedHelpers.callMethod(entry, "getServiceId"));
                        if (isOplusMediaCustomRow(serviceId)) {
                            targetController = controller;
                            break;
                        }
                    }

                    if (targetController == null)
                        return;

                    Object customRow = XposedHelpers.callMethod(targetController, "getOplusCustomRow");
                    if (customRow != null) {
                        if (!(boolean) param.args[0]) {
                            try {
                                Object stateController = XposedHelpers.getObjectField(param.thisObject, "statusBarStateController");
                                if (stateController != null && (int) XposedHelpers.callMethod(stateController, "getState") == 0) { // SHADE
                                    Object viewState = XposedHelpers.callMethod(customRow, "getViewState");
                                    if (viewState != null)
                                        XposedHelpers.setBooleanField(viewState, "gone", false);
                                }
                            } catch (NoSuchFieldError | NoSuchMethodError ignored) {
                                // Keep the visibility-only hook on older versions.
                            }
                        }
                        XposedHelpers.callMethod(customRow, "setVisibility", View.VISIBLE);
                    }
                }
            });

            /*XposedHelpers.findAndHookMethod("com.oplus.systemui.media.seedling.OplusMediaSeedlingController$mCallback$1", classLoader, "onKeyguardShowingChanged", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    param.setResult(null);
                    Object seedling = XposedHelpers.callMethod(XposedHelpers.getObjectField(XposedHelpers.getObjectField(param.thisObject, "this$0"), "mediaSeedling"), "get");
                    XposedHelpers.setBooleanField(seedling, "isShowKeyguard", true);
                    XposedHelpers.setBooleanField(seedling, "isOccluded", true);
                    XposedHelpers.callStaticMethod(seedling.getClass(), "postSeedlingsUpdate$default", seedling, "setKeyguardShowingChanged isShowKeyguard", 7);
                }
            });*/
        }
    }
    public boolean isOplusMediaCustomRow(String str) {
        return "268452006".equals(str) || "default_com.android.systemui_268452006".equals(str);
    }
}
