package com.deadk1ra.raspisanie;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import java.util.Calendar;

public class ScheduleWidget extends AppWidgetProvider {
  static final String TICK = "com.deadk1ra.raspisanie.TICK";

  @Override public void onReceive(Context c, Intent i) {
    super.onReceive(c, i);
    if (TICK.equals(i.getAction())) refresh(c);
  }
  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); }
  @Override public void onEnabled(Context c) { refresh(c); }

  static void refresh(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    int[] ids = m.getAppWidgetIds(new ComponentName(c, ScheduleWidget.class));
    if (ids.length == 0) return;
    m.updateAppWidget(ids, build(c));
    schedule(c);
  }
  static String ymd(Calendar c) {
    return String.format("%04d-%02d-%02d", c.get(Calendar.YEAR),
      c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
  }
  static Calendar day(String s) {
    Calendar c = Calendar.getInstance();
    c.set(Integer.parseInt(s.substring(0, 4)),
      Integer.parseInt(s.substring(5, 7)) - 1,
      Integer.parseInt(s.substring(8)), 0, 0, 0);
    c.set(Calendar.MILLISECOND, 0);
    return c;
  }
  static int diff(String a, String b) {
    return (int) Math.round(
      (day(b).getTimeInMillis() - day(a).getTimeInMillis()) / 86400000.0);
  }
  static String dm(String s) { return s.substring(8) + "." + s.substring(5, 7); }
  static String nm(String s) { return s.split("\\|", -1)[0]; }
  static String rm(String s) {
    String r = s.split("\\|", -1)[1];
    if (r.isEmpty()) return "";
    return r.equals("спортзал") ? r : "каб. " + r;
  }
  static String hm(int m) { return String.format("%02d:%02d", m / 60, m % 60); }
  static String j(String a, String b) { return b.isEmpty() ? a : a + " · " + b; }

  static RemoteViews build(Context c) {
    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
    Calendar n = Calendar.getInstance();
    int dow = n.get(Calendar.DAY_OF_WEEK) - 1;
    int min = n.get(Calendar.HOUR_OF_DAY) * 60 + n.get(Calendar.MINUTE);
    String[] L = Data.S[dow];
        String today = ymd(n);
    String[] vac = null;
    String nextVac = null;
    for (String[] x : Data.VAC) {
      if (today.compareTo(x[1]) >= 0 && today.compareTo(x[2]) <= 0) vac = x;
      else if (today.compareTo(x[1]) < 0 && nextVac == null) nextVac = x[1];
    }
    String[] L = vac != null ? new String[0] : Data.S[dow];
    int cur = -1, nxt = -1, first = -1;
    for (int i = 0; i < L.length; i++) {
      if (L[i].isEmpty()) continue;
      if (first < 0) first = i;
      if (min >= Data.T[i][0] && min < Data.T[i][1]) cur = i;
      if (nxt < 0 && Data.T[i][0] > min) nxt = i;
    }
    String t1, s1 = "", t2 = "—", s2 = "";
    if (cur >= 0) {
      t1 = nm(L[cur]);
      s1 = j("до " + hm(Data.T[cur][1]), rm(L[cur]));
    } else if (nxt >= 0) {
      t1 = min < Data.T[first][0] ? "До уроков" : "Перемена";
      s1 = "урок в " + hm(Data.T[nxt][0]);
    } else {
      t1 = first >= 0 ? "Уроки закончились" : "Выходной";
    }
    if (nxt >= 0) {
      t2 = nm(L[nxt]);
      s2 = j(hm(Data.T[nxt][0]), rm(L[nxt]));
    } else {
      for (int k = 1; k <= 7; k++) {
        int d = (dow + k) % 7;
        if (Data.S[d].length > 0) {
          t2 = nm(Data.S[d][0]);
          s2 = Data.DN[d] + " · " + hm(Data.T[0][0]);
          break;
        }
      }
    }
        if (vac != null) {
      t1 = "Каникулы";
      s1 = "до " + dm(vac[2]) + " · ещё " + (diff(today, vac[2]) + 1) + " дн.";
      Calendar x = day(vac[2]);
      x.add(Calendar.DAY_OF_MONTH, 1);
      while (Data.S[x.get(Calendar.DAY_OF_WEEK) - 1].length == 0)
        x.add(Calendar.DAY_OF_MONTH, 1);
      int d = x.get(Calendar.DAY_OF_WEEK) - 1;
      t2 = nm(Data.S[d][0]);
      s2 = Data.DN[d] + " " + dm(ymd(x)) + " · " + hm(Data.T[0][0]);
    }
    v.setTextViewText(R.id.vac, vac != null ? ""
      : (nextVac != null ? "До каникул: " + diff(today, nextVac) + " дн." : ""));
    v.setTextViewText(R.id.t1, t1);
    v.setTextViewText(R.id.s1, s1);
    v.setTextViewText(R.id.t2, t2);
    v.setTextViewText(R.id.s2, s2);
    PendingIntent open = PendingIntent.getActivity(c, 0,
      new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    v.setOnClickPendingIntent(R.id.root, open);
    return v;
  }

  // следующее обновление: ближайшее начало/конец урока
  static void schedule(Context c) {
    Calendar n = Calendar.getInstance();
    int dow = n.get(Calendar.DAY_OF_WEEK) - 1;
    int min = n.get(Calendar.HOUR_OF_DAY) * 60 + n.get(Calendar.MINUTE);
    int best = -1;
    if (Data.S[dow].length > 0)
      for (int[] p : Data.T) for (int x : p)
        if (x > min && (best < 0 || x < best)) best = x;
    Calendar t = (Calendar) n.clone();
    t.set(Calendar.SECOND, 0);
    t.set(Calendar.MILLISECOND, 0);
    if (best >= 0) {
      t.set(Calendar.HOUR_OF_DAY, best / 60);
      t.set(Calendar.MINUTE, best % 60);
    } else {
      t.add(Calendar.DAY_OF_MONTH, 1);
      t.set(Calendar.HOUR_OF_DAY, 0);
      t.set(Calendar.MINUTE, 1);
    }
    PendingIntent pi = PendingIntent.getBroadcast(c, 1,
      new Intent(c, ScheduleWidget.class).setAction(TICK),
      PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), pi);
  }
}
