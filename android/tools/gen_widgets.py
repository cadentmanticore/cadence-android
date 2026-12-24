#!/usr/bin/env python3
"""Generates widget layouts, provider metadata, receiver stubs and vector icons. Run from android/."""
import os, re

RES = "app/src/main/res"
PKG = "app/src/main/kotlin/com/cadentelite/cadence/widgets"
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'

def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        f.write(text)

def text(i, size, extra=""):
    return f'<TextView android:id="@+id/{i}" android:layout_width="match_parent" android:layout_height="wrap_content" android:maxLines="1" android:ellipsize="end" android:textSize="{size}sp" android:visibility="gone" {extra}/>'

def button(i, size=36):
    return f'<ImageView android:id="@+id/{i}" android:layout_width="0dp" android:layout_height="{size}dp" android:layout_weight="1" android:scaleType="centerInside" android:padding="6dp" android:visibility="gone" android:contentDescription="@string/widget_control"/>'

rows = "".join(
    f'<LinearLayout android:id="@+id/w_row{n}" android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1" android:gravity="center_vertical" android:visibility="gone">'
    f'<ImageView android:id="@+id/w_row{n}_art" android:layout_width="30dp" android:layout_height="30dp" android:layout_marginEnd="8dp" android:importantForAccessibility="no"/>'
    f'<TextView android:id="@+id/w_row{n}_text" android:layout_width="0dp" android:layout_weight="1" android:layout_height="wrap_content" android:maxLines="1" android:ellipsize="end" android:textSize="13sp"/>'
    "</LinearLayout>"
    for n in range(1, 7)
)
tiles = "".join(
    f'<ImageView android:id="@+id/w_tile{n}" android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="1" android:padding="3dp" android:scaleType="fitCenter" android:contentDescription="@string/widget_item"/>'
    for n in range(1, 5)
)
BG = '<ImageView android:id="@+id/w_bg" android:layout_width="match_parent" android:layout_height="match_parent" android:scaleType="fitXY" android:importantForAccessibility="no"/>'

write(f"{RES}/layout/w_stack.xml", f'''<FrameLayout {NS} android:id="@+id/w_root" android:layout_width="match_parent" android:layout_height="match_parent">
{BG}
<LinearLayout android:layout_width="match_parent" android:layout_height="match_parent" android:orientation="vertical" android:padding="12dp" android:gravity="center_vertical">
{text("w_header", 12, 'android:textStyle="bold"')}
<ImageView android:id="@+id/w_hero" android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1" android:scaleType="fitCenter" android:visibility="gone" android:contentDescription="@string/widget_artwork"/>
<TextClock android:id="@+id/w_clock" android:layout_width="match_parent" android:layout_height="wrap_content" android:gravity="center" android:textSize="40sp" android:format12Hour="h:mm" android:format24Hour="HH:mm" android:visibility="gone"/>
{text("w_title", 15, 'android:textStyle="bold"')}
{text("w_subtitle", 12)}
{rows}
<LinearLayout android:id="@+id/w_tiles" android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1" android:visibility="gone">{tiles}</LinearLayout>
<ProgressBar android:id="@+id/w_progress" style="?android:attr/progressBarStyleHorizontal" android:layout_width="match_parent" android:layout_height="6dp" android:progressDrawable="@drawable/w_progress" android:max="1000" android:visibility="gone"/>
<LinearLayout android:id="@+id/w_buttons" android:layout_width="match_parent" android:layout_height="wrap_content" android:gravity="center" android:visibility="gone">{"".join(button(f"w_btn{n}") for n in range(1, 6))}</LinearLayout>
</LinearLayout>
</FrameLayout>
''')

write(f"{RES}/layout/w_row.xml", f'''<FrameLayout {NS} android:id="@+id/w_root" android:layout_width="match_parent" android:layout_height="match_parent">
{BG}
<LinearLayout android:layout_width="match_parent" android:layout_height="match_parent" android:padding="8dp" android:gravity="center_vertical">
<ImageView android:id="@+id/w_hero" android:layout_width="48dp" android:layout_height="48dp" android:layout_marginEnd="10dp" android:visibility="gone" android:contentDescription="@string/widget_artwork"/>
<LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1" android:orientation="vertical">
{text("w_title", 14, 'android:textStyle="bold"')}
{text("w_subtitle", 12)}
</LinearLayout>
<LinearLayout android:id="@+id/w_buttons" android:layout_width="wrap_content" android:layout_height="wrap_content" android:visibility="gone">{"".join(f'<ImageView android:id="@+id/w_btn{n}" android:layout_width="38dp" android:layout_height="40dp" android:scaleType="centerInside" android:padding="6dp" android:visibility="gone" android:contentDescription="@string/widget_control"/>' for n in range(1, 4))}</LinearLayout>
</LinearLayout>
</FrameLayout>
''')

write(f"{RES}/drawable/w_progress.xml", f'''<layer-list {NS}>
<item android:id="@android:id/background"><shape><corners android:radius="3dp"/><solid android:color="#55888888"/></shape></item>
<item android:id="@android:id/progress"><clip><shape><corners android:radius="3dp"/><solid android:color="#FFFFFFFF"/></shape></clip></item>
</layer-list>
''')

# Widget catalogue: id, title, description, cellsWide, cellsTall, layout
WIDGETS = [
    ("COMPACT", "Compact Player", "Artwork and play button", 2, 1, "w_row"),
    ("STANDARD", "Music Player", "Artwork, track and transport", 4, 1, "w_row"),
    ("LARGE_ART", "Large Artwork", "Full cover with controls", 3, 3, "w_stack"),
    ("MINIMAL", "Minimal Player", "Text and one button", 3, 1, "w_row"),
    ("GLASS", "Glass Player", "Frosted player with progress", 4, 2, "w_stack"),
    ("LYRICS", "Lyrics", "The line being sung and the next", 4, 2, "w_stack"),
    ("FAVORITES", "Favorites", "Play your loved tracks", 3, 3, "w_stack"),
    ("RECENT", "Recently Played", "Four covers to resume", 4, 1, "w_stack"),
    ("ADDED", "Recently Added", "Newest files in your library", 3, 3, "w_stack"),
    ("PLAYLIST", "Playlist", "Tracks from a chosen playlist", 3, 3, "w_stack"),
    ("ALBUM", "Album", "An album cover and its tracks", 3, 3, "w_stack"),
    ("ARTIST", "Artist", "Play your top or chosen artist", 3, 2, "w_stack"),
    ("DOWNLOADS", "Downloads", "Offline tracks", 3, 3, "w_stack"),
    ("QUEUE", "Up Next", "The current queue", 3, 3, "w_stack"),
    ("HISTORY", "History", "What you played and when", 4, 3, "w_stack"),
    ("DISCOVERY", "Discovery", "Suggestions from your library", 3, 3, "w_stack"),
    ("SEARCH", "Search", "Jump straight into search", 4, 1, "w_row"),
    ("EQUALIZER", "Equalizer", "Toggle and cycle presets", 3, 1, "w_row"),
    ("TIMER", "Sleep Timer", "Stop after 15, 30 or 60 minutes", 3, 1, "w_row"),
    ("STATS", "Listening Stats", "Plays, hours and top artist", 3, 2, "w_stack"),
    ("SHORTCUTS", "Playlist Shortcuts", "Four playlists, one tap", 4, 2, "w_stack"),
    ("CLOCK", "Artwork Clock", "Time over the current cover", 3, 2, "w_stack"),
    ("COLLECTION", "Collection", "Songs, albums and artists", 3, 2, "w_stack"),
    ("CONTROLS", "Quick Controls", "Five playback buttons", 4, 1, "w_stack"),
    ("INFO", "Info Panel", "Choose date, battery, track and more", 3, 2, "w_stack"),
]

strings = ['<string name="widget_control">Playback control</string>', '<string name="widget_item">Play item</string>', '<string name="widget_artwork">Artwork</string>']
kinds, classes, receivers = [], [], []
for key, title, desc, w, h, layout in WIDGETS:
    low = key.lower()
    cls = "".join(p.capitalize() for p in key.split("_")) + "Widget"
    strings.append(f'<string name="widget_{low}_title">{title}</string>')
    strings.append(f'<string name="widget_{low}_desc">{desc}</string>')
    write(f"{RES}/xml/widget_{low}.xml", f'''<appwidget-provider {NS}
    android:minWidth="{w * 70 - 30}dp" android:minHeight="{h * 70 - 30}dp"
    android:targetCellWidth="{w}" android:targetCellHeight="{h}"
    android:minResizeWidth="110dp" android:minResizeHeight="40dp"
    android:resizeMode="horizontal|vertical" android:widgetCategory="home_screen"
    android:updatePeriodMillis="{1800000 if key in ('INFO', 'STATS') else 0}"
    android:initialLayout="@layout/{layout}" android:previewImage="@drawable/widget_preview"
    android:description="@string/widget_{low}_desc" android:widgetFeatures="reconfigurable|configuration_optional"
    android:configure="com.cadentelite.cadence.widgets.WidgetConfigActivity"/>
''')
    kinds.append(f'    {key}("{title}", "{desc}", R.layout.{layout}, {cls}::class.java),')
    classes.append(f"class {cls} : CadenceWidget(WidgetKind.{key})")
    receivers.append(f'''        <receiver android:name=".widgets.{cls}" android:exported="false" android:label="@string/widget_{low}_title">
            <intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE"/></intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/widget_{low}"/>
        </receiver>''')

write(f"{RES}/values/widgets.xml", "<resources>\n    " + "\n    ".join(strings) + "\n</resources>\n")
write(f"{PKG}/WidgetKinds.kt", "package com.cadentelite.cadence.widgets\n\nimport com.cadentelite.cadence.R\n\n// Generated by tools/gen_widgets.py\nenum class WidgetKind(val title: String, val description: String, val layout: Int, val provider: Class<out CadenceWidget>) {\n" + "\n".join(kinds) + "\n}\n\n" + "\n".join(classes) + "\n")
write("tools/receivers.xml", "\n".join(receivers) + "\n")

# Vector icons (Material paths on a 24 grid) used by widgets, notification and ambient display.
def vector(name, path, color="#FFFFFFFF"):
    write(f"{RES}/drawable/{name}.xml", f'<vector {NS} android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n    <path android:fillColor="{color}" android:pathData="{path}"/>\n</vector>\n')

vector("ic_play", "M8,5v14l11,-7z")
vector("ic_pause", "M6,19h4V5H6v14zM14,5v14h4V5h-4z")
vector("ic_next", "M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z")
vector("ic_previous", "M6,6h2v12H6zM9.5,12l8.5,6V6z")
vector("ic_shuffle", "M10.59,9.17L5.41,4 4,5.41l5.17,5.17 1.42,-1.41zM14.5,4l2.04,2.04L4,18.59 5.41,20 17.96,7.46 20,9.5V4h-5.5zM14.83,13.41l-1.41,1.41 3.13,3.13L14.5,20H20v-5.5l-2.04,2.04 -3.13,-3.13z")
vector("ic_shuffle_on", "M10.59,9.17L5.41,4 4,5.41l5.17,5.17 1.42,-1.41zM14.5,4l2.04,2.04L4,18.59 5.41,20 17.96,7.46 20,9.5V4h-5.5zM14.83,13.41l-1.41,1.41 3.13,3.13L14.5,20H20v-5.5l-2.04,2.04 -3.13,-3.13zM2,22h20v1.6H2z")
vector("ic_repeat", "M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zM17,17H7v-3l-4,4 4,4v-3h12v-6h-2v4z")
vector("ic_favorite", "M12,21.35l-1.45,-1.32C5.4,15.36 2,12.28 2,8.5 2,5.42 4.42,3 7.5,3c1.74,0 3.41,0.81 4.5,2.09C13.09,3.81 14.76,3 16.5,3 19.58,3 22,5.42 22,8.5c0,3.78 -3.4,6.86 -8.55,11.54L12,21.35z")
vector("ic_favorite_border", "M16.5,3c-1.74,0 -3.41,0.81 -4.5,2.09C10.91,3.81 9.24,3 7.5,3 4.42,3 2,5.42 2,8.5c0,3.78 3.4,6.86 8.55,11.54L12,21.35l1.45,-1.32C18.6,15.36 22,12.28 22,8.5 22,5.42 19.58,3 16.5,3zM12.1,18.55l-0.1,0.1 -0.1,-0.1C7.14,14.24 4,11.39 4,8.5 4,6.5 5.5,5 7.5,5c1.54,0 3.04,0.99 3.57,2.36h1.87C13.46,5.99 14.96,5 16.5,5c2,0 3.500,1.5 3.500,3.5 0,2.89 -3.14,5.74 -7.9,10.05z")
vector("ic_search", "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z")
vector("ic_equalizer", "M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2h10zM15,9h2V7h4V5h-4V3h-2v6z")
vector("ic_refresh", "M17.65,6.35C16.2,4.9 14.21,4 12,4c-4.42,0 -8,3.58 -8,8s3.58,8 8,8c3.73,0 6.84,-2.55 7.73,-6h-2.08c-0.82,2.33 -3.04,4 -5.65,4 -3.31,0 -6,-2.69 -6,-6s2.69,-6 6,-6c1.66,0 3.14,0.69 4.22,1.78L13,11h7V4l-2.35,2.35z")

MARK = "M58,27 L69,38 L52,55 L59,62 L59,52 L81,52 L81,64 L62,83 L58,83 L30,55 Z"
for name, color in (("ic_launcher_foreground", "#FFFFFFFF"), ("ic_launcher_foreground_ink", "#FF07080D"), ("ic_launcher_monochrome", "#FFFFFFFF")):
    write(f"{RES}/drawable/{name}.xml", f'<vector {NS} android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n    <path android:fillColor="{color}" android:pathData="{MARK}"/>\n</vector>\n')
write(f"{RES}/drawable/ic_stat_cadence.xml", f'<vector {NS} android:width="24dp" android:height="24dp" android:viewportWidth="60" android:viewportHeight="60">\n    <group android:translateX="-26" android:translateY="-25"><path android:fillColor="#FFFFFFFF" android:pathData="{MARK}"/></group>\n</vector>\n')
write(f"{RES}/drawable/widget_preview.xml", f'<layer-list {NS}>\n<item><shape><corners android:radius="22dp"/><gradient android:startColor="#FF3A3D55" android:endColor="#FF07080D" android:angle="270"/><stroke android:width="1dp" android:color="#88FFFFFF"/></shape></item>\n<item android:width="56dp" android:height="56dp" android:gravity="center" android:drawable="@drawable/ic_stat_cadence"/>\n</layer-list>\n')

# Launcher icons: default ink, white, silver and graphite alternates.
ICONS = {"ic_launcher": ("#FF07080D", "ic_launcher_foreground"), "ic_launcher_white": ("#FFFFFFFF", "ic_launcher_foreground_ink"),
         "ic_launcher_silver": ("#FFAEB2C8", "ic_launcher_foreground_ink"), "ic_launcher_graphite": ("#FF3A3D46", "ic_launcher_foreground")}
colors = []
for name, (bg, fg) in ICONS.items():
    colors.append(f'<color name="{name}_bg">{bg}</color>')
    body = f'<adaptive-icon {NS}>\n    <background android:drawable="@color/{name}_bg"/>\n    <foreground android:drawable="@drawable/{fg}"/>\n    <monochrome android:drawable="@drawable/ic_launcher_monochrome"/>\n</adaptive-icon>\n'
    write(f"{RES}/mipmap-anydpi-v26/{name}.xml", body)
    if name == "ic_launcher":
        write(f"{RES}/mipmap-anydpi-v26/ic_launcher_round.xml", body)
write(f"{RES}/values/ic_launcher_background.xml", "<resources>\n    " + "\n    ".join(colors) + "\n</resources>\n")
print(len(WIDGETS), "widgets generated")
