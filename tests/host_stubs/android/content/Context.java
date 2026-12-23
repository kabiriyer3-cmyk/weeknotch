package android.content;
/** Host-only test double; never packaged. */
public abstract class Context {
    public static final int MODE_PRIVATE = 0;
    public abstract String getPackageName();
    public abstract SharedPreferences getSharedPreferences(String name, int mode);
    public abstract void sendBroadcast(Intent i);
}
