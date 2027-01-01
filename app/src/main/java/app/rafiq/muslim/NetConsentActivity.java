package app.rafiq.muslim;

import android.app.Activity;
import android.content.Intent;
import android.net.VpnService;
import android.os.Bundle;
import android.widget.Toast;

/** Transparent helper: shows Android's one-time "connection request" (VPN) for «حارس النت», then blocks the app that was tapped. */
public class NetConsentActivity extends Activity {
    private static final int RQ = 7711;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent vi = null;
        try { vi = VpnService.prepare(this); } catch (Throwable ignored) { }
        if (vi == null) { done(true); return; } // already allowed
        try { startActivityForResult(vi, RQ); } catch (Throwable e) { done(false); }
    }

    @Override protected void onActivityResult(int rq, int res, Intent data) {
        super.onActivityResult(rq, res, data);
        if (rq == RQ) done(res == RESULT_OK);
    }

    private void done(boolean ok) {
        try {
            String pkg = getIntent() == null ? null : getIntent().getStringExtra("pkg");
            if (ok) {
                if (pkg != null && !pkg.isEmpty()) NetBlock.set(this, pkg, true);
                NetBlock.apply(this);
            } else {
                Toast.makeText(this, "لم يتم السماح بتشغيل حجب الإنترنت", Toast.LENGTH_LONG).show();
            }
            NetUsage.invalidate();
            WxWidget.pushAll(this);
        } catch (Throwable e) { Diag.log(this, "NET_CONSENT", String.valueOf(e)); }
        finish();
    }
}
