package de.robv.android.xposed.callbacks;

public class XC_LoadPackage {

    public static class LoadPackageParam {
        public String packageName;
        public String processName;
        public ClassLoader classLoader;
        public boolean isFirstApplication;

        public LoadPackageParam() {
        }

        public LoadPackageParam(String packageName, String processName, ClassLoader classLoader) {
            this.packageName = packageName;
            this.processName = processName;
            this.classLoader = classLoader;
            this.isFirstApplication = packageName.equals(processName);
        }
    }
}
