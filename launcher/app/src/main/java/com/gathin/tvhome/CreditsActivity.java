package com.gathin.tvhome;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Data attribution lives in About, keeping the everyday search surface quiet. */
public class CreditsActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        float density = getResources().getDisplayMetrics().density;
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.BLACK);
        page.setPadding((int)(56*density), (int)(48*density), (int)(56*density), (int)(32*density));
        TextView title = new TextView(this);
        title.setText(R.string.about_home); title.setTextSize(28); title.setTextColor(Color.WHITE);
        title.setTypeface(getResources().getFont(R.font.outfit));
        title.setFontVariationSettings("'wght' 400"); page.addView(title);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.tmdb_logo); logo.setContentDescription("TMDB");
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams((int)(154*density), (int)(20*density));
        logoParams.topMargin = (int)(36*density); page.addView(logo, logoParams);
        TextView credits = new TextView(this);
        credits.setText(R.string.search_credits); credits.setTextSize(18); credits.setTextColor(0xFFCCCCCC);
        credits.setTypeface(getResources().getFont(R.font.outfit)); credits.setFontVariationSettings("'wght' 400");
        credits.setPadding(0, (int)(24*density), 0, 0); page.addView(credits);
        setContentView(page);
    }
}
