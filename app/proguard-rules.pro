# Extreme R8 Shrinking & Code Optimization Rules
-optimizationpasses 5
-allowaccessmodification
-repackageclasses ''
-dontusemixedcaseclassnames
-renamesourcefileattribute ''
-dontwarn **

# Strip debug and verbose logging from release binaries to save memory and bytecode
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
}

# Keep entry points for Manifest components
-keep public class com.ambient.calculator2.MainActivity
-keep public class com.ambient.calculator2.CalculatorTileService
-keep public class com.ambient.calculator2.Mini_Calculator
