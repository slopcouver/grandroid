package ca.grandroid.sharing;

/**
 * Only shows new numbers for a phone, and ends a lock. Started from afar with adb; the manifest guards it with
 * a permission that the shell has and ordinary apps do not:
 * adb shell am start -n ca.grandroid.sharing/.CodeActivity
 */
public class CodeActivity extends MessagesActivity {
    @Override boolean onlyNumbers() { return true; }
}
