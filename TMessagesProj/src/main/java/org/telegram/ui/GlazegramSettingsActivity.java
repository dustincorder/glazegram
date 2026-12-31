package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;
import java.util.Locale;

public class GlazegramSettingsActivity extends BaseFragment {

    private static final String PREFS_NAME = "glazegram_prefs";
    private static final String KEY_CLASSIC_UI = "classic_ui";
    private static final String KEY_GHOST_MODE = "ghost_mode";
    private static final String KEY_HIDE_TYPING = "hide_typing";
    private static final String KEY_LOCAL_PREMIUM = "local_premium";

    private static final int ID_CLASSIC_UI = 1;
    private static final int ID_GHOST_MODE = 2;
    private static final int ID_HIDE_TYPING = 3;
    private static final int ID_LOCAL_PREMIUM = 4;
    private static final int ID_TEST_ALERT = 10;
    private static final int ID_TEST_BULLETIN = 11;
    private static final int ID_ABOUT = 12;

    private UniversalRecyclerView listView;
    private View headerView;

    private SharedPreferences getPrefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Glazegram Settings");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        header.setPadding(dp(24), dp(24), dp(24), dp(20));

        ImageView iconView = new ImageView(context);
        iconView.setImageResource(R.drawable.ic_launcher_dr);
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        header.addView(iconView, LayoutHelper.createLinear(68, 68, Gravity.CENTER_HORIZONTAL, 0, 0, 0, 12));

        TextView titleView = new TextView(context);
        titleView.setText("Glazegram");
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
        header.addView(titleView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 0, 0, 4));

        TextView subtitleView = new TextView(context);
        subtitleView.setText(getShortVersion());
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        subtitleView.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteGrayText));
        header.addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
        headerView = header;

        FrameLayout frameLayout = new FrameLayout(context);
        frameLayout.setBackgroundColor(getThemedColor(Theme.key_windowBackgroundGray));
        fragmentView = frameLayout;

        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, null);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        return fragmentView;
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        SharedPreferences prefs = getPrefs();

        items.add(UItem.asCustom(headerView));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader("Appearance & Privacy (Preview)"));
        items.add(UItem.asCheck(ID_CLASSIC_UI, "Classic UI (no Liquid Glass)").setChecked(prefs.getBoolean(KEY_CLASSIC_UI, true)));
        items.add(UItem.asCheck(ID_GHOST_MODE, "Ghost Mode").setChecked(prefs.getBoolean(KEY_GHOST_MODE, false)));
        items.add(UItem.asCheck(ID_HIDE_TYPING, "Hide Typing Indicator").setChecked(prefs.getBoolean(KEY_HIDE_TYPING, false)));
        items.add(UItem.asCheck(ID_LOCAL_PREMIUM, "Local Premium Badge").setChecked(prefs.getBoolean(KEY_LOCAL_PREMIUM, false)));
        items.add(UItem.asShadow("Test toggles saved locally in glazegram_prefs."));

        items.add(UItem.asHeader("Actions"));
        items.add(UItem.asButton(ID_TEST_ALERT, "Test Alert Dialog"));
        items.add(UItem.asButton(ID_TEST_BULLETIN, "Test Bulletin Toast"));
        items.add(UItem.asButton(ID_ABOUT, "About Glazegram"));
        items.add(UItem.asShadow(getShortVersion()));
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        SharedPreferences prefs = getPrefs();
        switch (item.id) {
            case ID_CLASSIC_UI: {
                boolean next = !prefs.getBoolean(KEY_CLASSIC_UI, true);
                prefs.edit().putBoolean(KEY_CLASSIC_UI, next).apply();
                listView.adapter.update(true);
                showGlazeBulletin(next ? "Classic UI enabled" : "Classic UI toggled off (requires restart)");
                break;
            }
            case ID_GHOST_MODE: {
                boolean next = !prefs.getBoolean(KEY_GHOST_MODE, false);
                prefs.edit().putBoolean(KEY_GHOST_MODE, next).apply();
                listView.adapter.update(true);
                break;
            }
            case ID_HIDE_TYPING: {
                boolean next = !prefs.getBoolean(KEY_HIDE_TYPING, false);
                prefs.edit().putBoolean(KEY_HIDE_TYPING, next).apply();
                listView.adapter.update(true);
                break;
            }
            case ID_LOCAL_PREMIUM: {
                boolean next = !prefs.getBoolean(KEY_LOCAL_PREMIUM, false);
                prefs.edit().putBoolean(KEY_LOCAL_PREMIUM, next).apply();
                listView.adapter.update(true);
                break;
            }
            case ID_TEST_ALERT: {
                if (getParentActivity() != null) {
                    new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                        .setTitle("Glazegram")
                        .setMessage("Test dialog works cleanly on 13.5.0 without Liquid Glass.")
                        .setPositiveButton("OK", null)
                        .show();
                }
                break;
            }
            case ID_TEST_BULLETIN: {
                showGlazeBulletin("Glazegram test bulletin");
                break;
            }
            case ID_ABOUT: {
                if (getParentActivity() != null) {
                    new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                        .setTitle("About Glazegram")
                        .setMessage(getShortVersion() + "\nPackage: " + ApplicationLoader.applicationContext.getPackageName() + "\nClassic UI (pre-Liquid Glass)")
                        .setPositiveButton("Close", null)
                        .show();
                }
                break;
            }
        }
    }

    private void showGlazeBulletin(CharSequence text) {
        Context ctx = getContext();
        Drawable icon = ctx != null ? ContextCompat.getDrawable(ctx, R.drawable.settings_glazegram) : null;
        if (icon != null) {
            icon = icon.mutate();
            BulletinFactory.of(this).createSimpleBulletin(icon, text).show();
        } else {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.info, text).show();
        }
    }

    private String getShortVersion() {
        try {
            PackageInfo pInfo = ApplicationLoader.applicationContext.getPackageManager()
                .getPackageInfo(ApplicationLoader.applicationContext.getPackageName(), 0);
            return String.format(Locale.US, "Glazegram v%s (%d) • %s", pInfo.versionName, pInfo.versionCode / 10, Build.CPU_ABI);
        } catch (Exception e) {
            return "Glazegram";
        }
    }
}
