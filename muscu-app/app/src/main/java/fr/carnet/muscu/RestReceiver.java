package fr.carnet.muscu;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Reçoit l'alarme de fin de repos et les boutons de la notification. */
public class RestReceiver extends BroadcastReceiver {
  @Override
  public void onReceive(Context c, Intent i) {
    String a = i.getAction();
    if (RestTimer.ACT_END.equals(a)) {
      RestTimer.finish(c);
    } else if (RestTimer.ACT_PLUS.equals(a)) {
      RestTimer.plus30(c);
      RestTimer.syncToWeb(c);
    } else if (RestTimer.ACT_STOP.equals(a)) {
      RestTimer.stop(c);
      RestTimer.syncToWeb(c);
    }
  }
}
