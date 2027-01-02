package com.fisilti.app2;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.*;

/** "+" menüsündeki Oyunlar sayfası. */
final class Oyunlar {
  static void ac(MesajActivity a) {
    Ui ui = a.ui;
    a.screen(0xFF5C1238);
    FrameLayout layer = a.overlay;
    layer.setOnClickListener(null);
    layer.addView(new Giris.Gokyuzu(a, ui), -1, -1);
    ScrollView sc = new ScrollView(a);
    sc.setVerticalScrollBarEnabled(false);
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(ui.px(18), ui.px(46), ui.px(18), ui.px(30));

    TextView title = ui.center("Oyunlar 🎀", 32, Color.WHITE, ui.black);
    title.setShadowLayer(16, 0, 4, 0x55500030);
    col.addView(title, -1, -2);
    LinearLayout faces = new LinearLayout(a);
    faces.setGravity(Gravity.CENTER);
    for (Bitmap face : new Bitmap[]{a.round(), a.peerRound()}) {
      if (faces.getChildCount() > 0) faces.addView(ui.center("💞", 22, Color.WHITE, ui.bold), Ui.lp(-2, -2, ui.px(10), 0, ui.px(10), 0));
      ImageView v = new ImageView(a);
      if (face != null) v.setImageBitmap(face);
      else { v.setImageDrawable(ui.icon(Ui.I_USER, Color.WHITE, 30)); v.setScaleType(ImageView.ScaleType.CENTER); }
      v.setBackground(ui.pill(0x55FFFFFF, 99, 0xCCFFFFFF));
      faces.addView(v, ui.px(68), ui.px(68));
    }
    col.addView(faces, Ui.lp(-1, -2, 0, ui.px(12), 0, ui.px(20)));

    String[][] games = {{"🎱", "Bilardo", "İki kişilik, kendi telefonunuzdan"}, {"🎲", "Tavla", "yakında"}, {"🐰", "Tombala", "yakında"},
        {"⚫", "Domino", "yakında"}, {"🃏", "Renkler", "yakında"}, {"🀄", "Okey", "yakında"}};
    for (int i = 0; i < games.length; i++) {
      boolean ready = i == 0;
      LinearLayout card = new LinearLayout(a);
      card.setGravity(Gravity.CENTER_VERTICAL);
      card.setPadding(ui.px(18), ui.px(12), ui.px(18), ui.px(12));
      card.setBackground(ui.pill(ready ? 0xF7FFF0F6 : 0x40FFFFFF, 30, 0x99FFFFFF));
      card.addView(ui.center(games[i][0], 34, Color.BLACK, ui.bold), ui.px(52), -2);
      LinearLayout text = new LinearLayout(a);
      text.setOrientation(LinearLayout.VERTICAL);
      text.addView(ui.label(games[i][1], 20, ready ? 0xFF8D1F55 : Color.WHITE, ui.black));
      text.addView(ui.label(games[i][2], 12.5f, ready ? 0xFFD9307A : 0xCCFFFFFF, ui.semi));
      card.addView(text, Ui.lp(-2, -2, ui.px(12), 0, 0, 0));
      if (ready) {
        Ui.press(card);
        card.setOnClickListener(v -> {
          a.screen(0xFFF7A8C8);
          a.overlay.setOnClickListener(null);
          a.overlay.addView(new Bilardo(a), -1, -1);
        });
      }
      col.addView(card, Ui.lp(-1, ui.px(ready ? 96 : 68), 0, 0, 0, ui.px(12)));
      ui.enter(card, 0, 40, .85f, 450, 80 + i * 60);
    }
    sc.addView(col);
    layer.addView(sc, -1, -1);
  }
}
