package android.content;
/** Host-only test double; never packaged. */
public class Intent {
    public final String action;
    public String receiver, recipientPackage;
    public Intent(String action) { this.action = action; }
    public Intent setClassName(Context c, String receiver) {
        this.receiver = receiver; this.recipientPackage = c.getPackageName(); return this;
    }
}
