// Minimal subset of the public Custom Tabs Binder protocol.
// Transaction IDs are the stable AndroidX protocol IDs, not app-defined IDs.
package android.support.customtabs;
import android.support.customtabs.ICustomTabsCallback;
interface ICustomTabsService {
    boolean warmup(long flags) = 1;
    boolean newSession(in ICustomTabsCallback callback) = 2;
}
