package com.example.storagespoof512;

import android.os.StatFs;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;

import java.io.File;
import java.lang.reflect.Method;
import java.util.List;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class StorageSpoofHook implements IXposedHookLoadPackage {

    private static final long TARGET_TOTAL_BYTES = 512L * 1024L * 1024L * 1024L; // 512 GiB
    private static final long BASE_REAL_BYTES = 256L * 1024L * 1024L * 1024L;   // 256 GiB مرجعي

    @Override
    public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!"com.android.settings".equals(lpparam.packageName)
                && !"com.android.settings.intelligence".equals(lpparam.packageName)) {
            return;
        }

        XposedBridge.log("StorageSpoof512 hooked: " + lpparam.packageName);

        hookStatFs(lpparam.classLoader);
        hookFileSizeMethods(lpparam.classLoader);
        hookStorageStats(lpparam.classLoader);
    }

    private void hookStatFs(ClassLoader classLoader) {
        try {
            Class<?> statFsClass = XposedHelpers.findClass("android.os.StatFs", classLoader);

            XposedHelpers.findAndHookMethod(statFsClass, "getTotalBytes", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    long orig = (long) param.getResult();
                    if (orig > 0) {
                        param.setResult(scaleTotal(orig));
                    }
                }
            });

            XposedHelpers.findAndHookMethod(statFsClass, "getBlockCountLong", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    StatFs statFs = (StatFs) param.thisObject;
                    long blockSize = statFs.getBlockSizeLong();
                    long origBytes = ((long) param.getResult()) * blockSize;
                    if (origBytes > 0 && blockSize > 0) {
                        param.setResult(scaleTotal(origBytes) / blockSize);
                    }
                }
            });

            XposedHelpers.findAndHookMethod(statFsClass, "getAvailableBytes", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    long orig = (long) param.getResult();
                    if (orig >= 0) {
                        param.setResult(scaleFree(orig));
                    }
                }
            });

            XposedHelpers.findAndHookMethod(statFsClass, "getFreeBytes", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    long orig = (long) param.getResult();
                    if (orig >= 0) {
                        param.setResult(scaleFree(orig));
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("StorageSpoof512 StatFs hook error: " + t.getMessage());
        }
    }

    private void hookFileSizeMethods(ClassLoader classLoader) {
        try {
            XposedHelpers.findAndHookMethod(File.class, "getTotalSpace", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    long orig = (long) param.getResult();
                    if (orig > 0) {
                        param.setResult(scaleTotal(orig));
                    }
                }
            });

            XposedHelpers.findAndHookMethod(File.class, "getFreeSpace", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    long orig = (long) param.getResult();
                    if (orig >= 0) {
                        param.setResult(scaleFree(orig));
                    }
                }
            });

            XposedHelpers.findAndHookMethod(File.class, "getUsableSpace", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    long orig = (long) param.getResult();
                    if (orig >= 0) {
                        param.setResult(scaleFree(orig));
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("StorageSpoof512 File hook error: " + t.getMessage());
        }
    }

    private void hookStorageStats(ClassLoader classLoader) {
        try {
            Class<?> storageStatsManagerClass = XposedHelpers.findClassIfExists(
                    "android.app.usage.StorageStatsManager", classLoader);
            if (storageStatsManagerClass != null) {
                XposedHelpers.findAndHookMethod(
                        storageStatsManagerClass,
                        "getTotalBytes",
                        String.class,
                        new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                long orig = (long) param.getResult();
                                if (orig > 0) {
                                    param.setResult(scaleTotal(orig));
                                }
                            }
                        }
                );

                XposedHelpers.findAndHookMethod(
                        storageStatsManagerClass,
                        "getFreeBytes",
                        String.class,
                        new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                long orig = (long) param.getResult();
                                if (orig >= 0) {
                                    param.setResult(scaleFree(orig));
                                }
                            }
                        }
                );
            }
        } catch (Throwable t) {
            XposedBridge.log("StorageSpoof512 StorageStatsManager hook error: " + t.getMessage());
        }
    }

    private long scaleTotal(long realTotal) {
        if (realTotal <= 0) return TARGET_TOTAL_BYTES;
        return TARGET_TOTAL_BYTES;
    }

    private long scaleFree(long realFree) {
        if (realFree < 0) return 0L;
        long extra = TARGET_TOTAL_BYTES - BASE_REAL_BYTES;
        long spoofedFree = realFree + (extra > 0 ? extra : 0L);
        return Math.min(spoofedFree, TARGET_TOTAL_BYTES);
    }
        }
                  
