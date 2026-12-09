// THROWAWAY trial code (test A1). Not part of the app.
package trial.powercalendar.a1alarm;

import android.content.pm.ServiceInfo;

/** Declared foregroundServiceType="systemExempted". Used by S2. */
public class ExemptFgsService extends AlarmFgsBase {
    @Override
    int fgsType() {
        return ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED;
    }

    @Override
    String typeName() {
        return "systemExempted";
    }

    @Override
    int notifId() {
        return Notifs.ID_EXEMPT_FGS;
    }
}
