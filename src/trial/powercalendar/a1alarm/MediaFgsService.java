// THROWAWAY trial code (test A1). Not part of the app.
package trial.powercalendar.a1alarm;

import android.content.pm.ServiceInfo;

/** Declared foregroundServiceType="mediaPlayback". Used by S1, S4, S5. */
public class MediaFgsService extends AlarmFgsBase {
    @Override
    int fgsType() {
        return ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK;
    }

    @Override
    String typeName() {
        return "mediaPlayback";
    }

    @Override
    int notifId() {
        return Notifs.ID_MEDIA_FGS;
    }
}
