package nep.timeline.show_media;

import android.content.Context;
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

            try {
                XposedHelpers.findAndHookMethod("com.oplus.systemui.statusbar.notification.customcard.OplusCustomRow", classLoader, "setExpandAnimationRunning", boolean.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        View customRow = (View) param.thisObject;
                        if ((boolean) param.args[0] || customRow.getVisibility() != View.GONE
                                || !customRow.isAttachedToWindow())
                            return;

                        Object entry = XposedHelpers.callMethod(customRow, "getEntry");
                        if (entry == null)
                            return;
                        String serviceId = String.valueOf(XposedHelpers.callMethod(entry, "getServiceId"));
                        if (isOplusMediaCustomRow(serviceId)) {
                            Object viewState = XposedHelpers.callMethod(customRow, "getViewState");
                            if (viewState != null)
                                XposedHelpers.setBooleanField(viewState, "gone", false);
                            customRow.setVisibility(View.VISIBLE);
                        }
                    }
                });
            } catch (XposedHelpers.ClassNotFoundError | NoSuchMethodError ignored) {
            }

            try {
                XposedHelpers.findAndHookMethod("com.oplus.systemui.statusbar.seeding.SeedlingCardProvider", classLoader, "createPluginContentProvider", Context.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        hookMediaTextUpdates(((Context) param.args[0]).getClassLoader());
                    }
                });
            } catch (XposedHelpers.ClassNotFoundError | NoSuchMethodError ignored) {
            }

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

    private void hookMediaTextUpdates(ClassLoader classLoader) {
        try {
            Class<?> update = XposedHelpers.findClass("com.oplus.systemui.plugins.shared.template.section.media.MPSectionViewModel$canUpdateLyric$1", classLoader);
            Class<?> configClass = XposedHelpers.findClass("com.oplus.systemui.plugins.shared.data.model.h", classLoader);
            XposedHelpers.findField(update, "L$0");
            XposedHelpers.findField(update, "Z$0");
            XposedHelpers.findField(update, "Z$1");
            XposedHelpers.findField(configClass, "x");
            XposedHelpers.findField(configClass, "v");
            XposedHelpers.findField(configClass, "j");

            synchronized (update) {
                if (XposedHelpers.getAdditionalStaticField(update, "ShowMedia.textHook") != null)
                    return;

                XposedHelpers.findAndHookMethod(update, "invokeSuspend", Object.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!Boolean.FALSE.equals(param.getResult())
                                || !XposedHelpers.getBooleanField(param.thisObject, "Z$0")
                                || XposedHelpers.getBooleanField(param.thisObject, "Z$1"))
                            return;

                        Object config = XposedHelpers.getObjectField(param.thisObject, "L$0");
                        // isNotificationCard, keyguardShowing, isScreenOn
                        if (configClass.isInstance(config) && XposedHelpers.getBooleanField(config, "x")
                                && !XposedHelpers.getBooleanField(config, "v") && XposedHelpers.getBooleanField(config, "j"))
                            param.setResult(true);
                    }
                });
                XposedHelpers.setAdditionalStaticField(update, "ShowMedia.textHook", true);
                hookMediaLyricRefresh(classLoader, configClass, "8", "Q"); // Lyric mode
                hookMediaLyricRefresh(classLoader, configClass, "11", "L"); // Playback position
            }
        } catch (XposedHelpers.ClassNotFoundError | NoSuchMethodError | NoSuchFieldError ignored) {
        }
    }

    private void hookMediaLyricRefresh(ClassLoader classLoader, Class<?> configClass, String collector, String method) {
        try {
            XposedHelpers.findField(configClass, "f");
            XposedHelpers.findAndHookMethod("com.oplus.systemui.plugins.shared.template.section.media.MediaPlayerSection$updatePageContent$1$" + collector + "$2", classLoader, "invokeSuspend", Object.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.hasThrowable())
                        return;

                    Object section = XposedHelpers.getObjectField(param.thisObject, "this$0");
                    Object model = XposedHelpers.getObjectField(section, "l");
                    Object config = XposedHelpers.callMethod(XposedHelpers.getObjectField(model, "c"), "getValue");
                    if (!configClass.isInstance(config) || !XposedHelpers.getBooleanField(config, "x")
                            || XposedHelpers.getBooleanField(config, "v") || XposedHelpers.getBooleanField(config, "f")
                            || !Boolean.TRUE.equals(XposedHelpers.callMethod(XposedHelpers.getObjectField(model, "b0"), "getValue")))
                        return;

                    Object parent = XposedHelpers.getObjectField(model, "d");
                    if (Boolean.FALSE.equals(XposedHelpers.callMethod(XposedHelpers.callMethod(parent, "g"), "getValue")))
                        XposedHelpers.callMethod(section, method, false);
                }
            });
        } catch (XposedHelpers.ClassNotFoundError | NoSuchMethodError | NoSuchFieldError ignored) {
        }
    }

    public boolean isOplusMediaCustomRow(String str) {
        return "268452006".equals(str) || "default_com.android.systemui_268452006".equals(str);
    }
}
