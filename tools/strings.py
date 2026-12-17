"""Source of truth for app strings in Arabic (default) and English.

Run: python3 tools/strings.py  -> writes androidApp/src/main/res/values{,-ar}/strings.xml
English is the fallback for device languages other than Arabic.
"""
from pathlib import Path
from xml.sax.saxutils import escape

S = {
    "app_name": ("بادية", "Badiya"),
    "channel_recording": ("تسجيل المسار", "Track recording"),
    "channel_downloads": ("تنزيل الخرائط", "Map downloads"),
    "channel_alerts": ("تنبيهات الملاحة", "Navigation alerts"),
    "tab_map": ("الخريطة", "Map"),
    "tab_places": ("الأماكن", "Places"),
    "tab_compass": ("البوصلة", "Compass"),
    "tab_rain": ("المطر", "Rain"),
    "tab_calendar": ("التقويم", "Calendar"),
    "back": ("رجوع", "Back"),
    "close": ("إغلاق", "Close"),
    "clear": ("امسح", "Clear"),
    "cancel": ("إلغاء", "Cancel"),
    "save": ("احفظ", "Save"),
    "delete": ("احذف", "Delete"),
    "share": ("شارك", "Share"),
    "rename": ("غيّر الاسم", "Rename"),
    "all": ("الكل", "All"),
    "list_separator": ("، ", ", "),
    "settings": ("الإعدادات", "Settings"),
    "try_again": ("حاول مجدداً", "Try again"),
    "later": ("لاحقاً", "Later"),
    "not_now": ("ليس الآن", "Not now"),
    # GPS
    "gps_strong": ("إشارة قوية", "Strong signal"),
    "gps_weak": ("إشارة ضعيفة", "Weak signal"),
    "gps_lost": ("لا إشارة", "No signal"),
    "gps_off": ("الموقع مغلق", "Location off"),
    "waiting_for_gps": ("ننتظر إشارة الموقع", "Waiting for a GPS fix"),
    # Compass
    "tali": ("طالع", "Tali'"),
    "letter_n": ("ش", "N"), "letter_e": ("ق", "E"), "letter_s": ("ج", "S"), "letter_w": ("غ", "W"),
    "compass_description": ("البوصلة، الاتجاه %1$s %2$s", "Compass, heading %1$s %2$s"),
    "prayer_in": ("صلاة %1$s بعد", "%1$s in"),
    "prayers_done_today": ("انتهت صلوات اليوم", "All prayers done today"),
    "day_x_of_y": ("اليوم %1$s من %2$s", "Day %1$s of %2$s"),
    "altitude_m": ("الارتفاع %1$s م", "Altitude %1$s m"),
    "copy_coordinates": ("نسخ الإحداثيات", "Copy coordinates"),
    "share_location": ("مشاركة الموقع", "Share location"),
    "share_location_text": ("موقعي: %1$s\n%2$s", "My location: %1$s\n%2$s"),
    "save_this_location": ("احفظ هذا الموقع", "Save this spot"),
    "my_car": ("سيارتي", "My car"),
    # Map
    "map_search_hint": ("مكان، درب، أو إحداثيات", "Place, track or coordinates"),
    "map_layers": ("طبقات الخريطة", "Map layers"),
    "zoom_in": ("تكبير", "Zoom in"),
    "zoom_out": ("تصغير", "Zoom out"),
    "north_up": ("الشمال للأعلى", "North up"),
    "my_location": ("موقعي", "My location"),
    "start_recording": ("ابدأ تسجيل المسار", "Start recording"),
    "open_recording": ("التسجيل الجاري", "Current recording"),
    "default_track_name": ("رحلة جديدة", "New trip"),
    "no_map_title": ("لا توجد خريطة على جهازك بعد", "No offline map yet"),
    "no_map_body": ("نزّل خريطة منطقتك مرة واحدة وأنت على الشبكة، وتعمل بعدها في البر بلا تغطية.",
                    "Download your region once while you have a connection; it then works in the desert with no coverage."),
    "download_region_map": ("نزّل خريطة منطقتك", "Download your region"),
    "dropped_pin": ("نقطة على الخريطة", "Dropped pin"),
    "from_source": ("من %1$s", "from %1$s"),
    "added_by_you": ("أضفته أنت", "Added by you"),
    "approximate_position": ("موقع تقريبي", "Approximate position"),
    "add_favorite": ("إضافة إلى المفضلة", "Add to favourites"),
    "remove_favorite": ("إزالة من المفضلة", "Remove from favourites"),
    "go_there": ("انطلق إليها", "Go there"),
    "coordinate_result": ("إحداثيات", "Coordinates"),
    "no_search_results": ("لا نتائج", "No results"),
    "no_search_results_body": ("جرّب جزءاً من الاسم، أو الصق الإحداثيات.", "Try part of the name, or paste coordinates."),
    "layer_hillshade": ("تضاريس مظللة", "Hillshade"),
    "layer_contours": ("خطوط الكنتور", "Contour lines"),
    "layer_imagery": ("صور الأقمار الصناعية", "Satellite imagery"),
    "layer_not_downloaded": ("غير منزّلة لمنطقتك", "Not downloaded for your region"),
    "manage_map_packs": ("إدارة خرائط المناطق", "Manage map packs"),
    # Places
    "places_search_hint": ("ابحث بالاسم، مثل روضة أو بئر", "Search by name, like a rawda or a well"),
    "my_places": ("أماكني", "Mine"),
    "favorites": ("المفضلة", "Favourites"),
    "recent": ("الأخيرة", "Recent"),
    "nearest_first": ("الأقرب أولاً", "Nearest first"),
    "sorted_by_location": ("مرتبة حسب موقعك الآن", "Sorted by where you are now"),
    "no_places_title": ("لا أماكن بعد", "No places yet"),
    "no_places_body": ("احفظ مخيمك أو بئراً تعرفها، أو نزّل خريطة منطقتك لتظهر أسماء الروضات والآبار والأودية.",
                       "Save your camp or a well you know, or download your region to see rawdas, wells and wadis."),
    "my_tracks": ("مساراتي", "My tracks"),
    "enter_coordinates": ("أدخل إحداثيات", "Enter coordinates"),
    "add_place_here": ("أضف مكاناً هنا", "Add a place here"),
    "new_place": ("مكان جديد", "New place"),
    "edit_place": ("تعديل المكان", "Edit place"),
    "place_name": ("الاسم", "Name"),
    "place_kind": ("النوع", "Type"),
    "coordinates": ("الإحداثيات", "Coordinates"),
    "coordinates_not_understood": ("لم نفهم هذه الإحداثيات.", "Those coordinates weren't understood."),
    "notes": ("ملاحظات", "Notes"),
    # Navigate
    "arrived": ("وصلت", "You have arrived"),
    "off_track": ("خرجت عن المسار بمقدار %1$s", "Off the track by %1$s"),
    "target_is": ("الهدف %1$s", "Target is %1$s"),
    "head_towards": ("اتجه نحو %1$s", "Head %1$s"),
    "hold_phone_flat": ("أمسك الهاتف مستوياً لتظهر جهة الهدف", "Hold the phone flat to see which way"),
    "trackback_hint": ("ترجع على خطاك المسجّلة", "Going back along your recorded steps"),
    "arrival": ("الوصول", "Arrival"),
    "straight_line_warning": ("خط مستقيم، وليس طريقاً مضموناً. تحقق من التضاريس قبل السير.",
                              "A straight line, not a known route. Check the terrain before you go."),
    "end_navigation": ("إنهاء التوجيه", "End navigation"),
    # Recording
    "recording_now": ("يسجّل الآن", "Recording"),
    "recording_paused": ("التسجيل متوقف مؤقتاً", "Recording paused"),
    "recording_notification_text": ("قطعت %1$s", "%1$s so far"),
    "pause": ("إيقاف مؤقت", "Pause"),
    "resume": ("استئناف", "Resume"),
    "finish_and_save": ("أنهِ واحفظ", "Finish and save"),
    "mark_here": ("علامة هنا", "Mark here"),
    "distance": ("المسافة", "Distance"),
    "speed": ("السرعة", "Speed"),
    "altitude": ("الارتفاع", "Altitude"),
    "unit_m": ("م", "m"),
    "continues_screen_off": ("يستمر والشاشة مطفأة", "Keeps going with the screen off"),
    # Car
    "no_car_title": ("لم تحفظ موقع سيارتك", "Your car isn't saved"),
    "no_car_body": ("احفظه قبل أن تبتعد عنها مشياً، ويدلك التطبيق عليها بلا تغطية.",
                    "Save it before you walk away; the app leads you back with no coverage."),
    "save_car_here": ("احفظ موقع سيارتي هنا", "Save my car here"),
    "car_is": ("سيارتك %1$s", "Your car is %1$s"),
    "direction": ("الجهة", "Direction"),
    "walking": ("مشياً", "On foot"),
    "about_x": ("نحو %1$s", "About %1$s"),
    "saved_at": ("حفظتها الساعة %1$s، بدقة ±%2$s م", "Saved at %1$s, ±%2$s m"),
    "walked_since_car": ("سجّلت خطاك منذ تركتها", "Your steps since you left it are recorded"),
    "back_on_your_steps": ("ارجع على خطاك", "Back on your steps"),
    "save_car_again": ("احفظ موقعها هنا من جديد", "Save it here again"),
    # Coordinates
    "paste_hint": ("الصق أي نص أو رابط فيه موقع", "Paste any text or link with a location"),
    "swap_warning": ("يبدو أن خط العرض والطول مقلوبان، فالنقطة بهذا الترتيب تقع خارج المنطقة.",
                     "Latitude and longitude look swapped: in this order the point falls outside the region."),
    "use_corrected_order": ("اعتمد الترتيب المصحح", "Use the corrected order"),
    "keep_as_typed": ("أبقِه كما كتبته", "Keep it as typed"),
    "understood_location": ("الموقع المفهوم", "Understood location"),
    "near_place": ("قرب %1$s", "Near %1$s"),
    "from_you": ("على بعد %1$s منك", "%1$s from you"),
    "fmt_decimal": ("عشري", "Decimal"),
    "fmt_dms": ("بالثواني", "Degrees, minutes, seconds"),
    "fmt_ddm": ("قارمن", "Garmin"),
    "fmt_utm": ("UTM", "UTM"),
    "go_to_it": ("انطلق إليه", "Go to it"),
    "save_it": ("احفظه", "Save it"),
    # Calendar
    "today": ("اليوم", "Today"),
    "seasons": ("المواسم", "Seasons"),
    "tawali": ("الطوالع", "Tawali'"),
    "durur": ("الدرور", "Durur"),
    "season": ("الموسم", "Season"),
    "astronomical_season": ("الفصل", "Astronomical season"),
    "next_in_days": ("يليه %1$s بعد %2$s يوماً", "%1$s follows in %2$s days"),
    "moon_details": ("في منزلة %1$s، مضاء %2$s٪، والاقتران بعد %3$s يوماً تقريباً",
                     "In the mansion of %1$s, %2$s%% lit, new moon in about %3$s days"),
    "prayer_method_note": ("مواقيت الصلاة بطريقة أم القرى، محسوبة لموقعك دون اتصال.",
                           "Prayer times use the Umm al-Qura method, computed offline for your position."),
    "season_note": ("مواعيد المواسم والطوالع بحسب الحساب النجدي الشائع، وقد تختلف قليلاً بين المناطق.",
                    "Season and tali' dates follow the common Najdi reckoning and vary slightly by region."),
    "durur_position": ("الدر %1$s من %2$s", "The %1$s of the %2$s"),
    "durur_day": ("اليوم %1$s منذ طلوع سهيل", "Day %1$s since Suhail rose"),
    "durur_note": ("الدرور حساب أهل البادية بالعشرات من طلوع سهيل، كل مئة يوم منها فصل.",
                   "The durur count the year in tens of days from the rising of Suhail; each hundred is a season."),
    "hundred_1": ("المية الأولى", "first hundred"), "hundred_2": ("المية الثانية", "second hundred"),
    "hundred_3": ("المية الثالثة", "third hundred"), "hundred_4": ("آخر السنة", "last days"),
    "suhail_in": ("يطلع سهيل بعد %1$s يوماً", "Suhail rises in %1$s days"),
    "advice_cold": ("أشد ليالي البرد، احمل غطاءً إضافياً للمبيت", "The coldest nights: take extra bedding"),
    "advice_aqarib": ("تقلب في الجو ورياح باردة، انتبه للعواصف الرملية", "Changeable weather and cold winds: watch for sandstorms"),
    "advice_wasm": ("موسم الوسم، أمطاره تحيي الروضات في الربيع", "Al-Wasm: its rains bring the rawdas to life in spring"),
    "advice_heat": ("حر شديد، احمل ماءً يكفي ضعف ما تتوقع", "Fierce heat: carry twice the water you expect"),
    "sky_tonight": ("سماء الليلة", "Tonight's sky"),
    "sky_description": ("خريطة السماء، %1$d نجماً ظاهراً", "Sky map, %1$d stars visible"),
    "azimuth": ("السمت", "Azimuth"),
    "magnitude": ("اللمعان", "Magnitude"),
    "look_towards": ("واجه %1$s وارفع نظرك %2$s", "Face %1$s and look %2$s"),
    "alt_overhead": ("قريباً من سمت رأسك", "almost straight up"),
    "alt_high": ("إلى منتصف السماء", "halfway up the sky"),
    "alt_low": ("قريباً من الأفق", "low near the horizon"),
    # Rain
    "last_24h": ("آخر 24 ساعة", "Last 24 hours"),
    "last_week": ("آخر أسبوع", "Last week"),
    "last_84_days": ("آخر 84 يوماً", "Last 84 days"),
    "rain_coming_title": ("خرائط المطر قادمة في التحديث القادم", "Rain maps arrive in the next update"),
    "rain_coming_body": ("سنعرض أين نزل المطر حولك من بيانات الأقمار الصناعية، لتعرف أي الروضات ستخضر. لا نعرض شيئاً قبل أن تكون البيانات حقيقية.",
                         "You'll see where rain fell around you from satellite data, so you know which rawdas will turn green. Nothing is shown until the data is real."),
    "rain_disclaimer": ("تقدير من بيانات الأقمار الصناعية، وقد يختلف عن المطر الفعلي على الأرض.",
                        "An estimate from satellite data; it can differ from the rain on the ground."),
    # Tracks
    "import_gpx": ("استيراد ملف GPX", "Import GPX"),
    "gpx_import_failed": ("تعذرت قراءة الملف، تأكد أنه GPX.", "The file couldn't be read. Check it's a GPX file."),
    "gpx_imported": ("استوردنا الملف إلى مساراتك وأماكنك.", "Imported into your tracks and places."),
    "imported_track": ("مسار مستورد", "Imported track"),
    "imported_point": ("نقطة مستوردة", "Imported point"),
    "no_tracks_title": ("لا مسارات بعد", "No tracks yet"),
    "no_tracks_body": ("اضغط زر التسجيل على الخريطة قبل أن تنطلق، ويحفظ التطبيق خطاك حتى والشاشة مطفأة.",
                       "Press record on the map before you set off; the app keeps your steps even with the screen off."),
    "duration": ("المدة", "Duration"),
    "average_speed": ("متوسط السرعة", "Average speed"),
    "max_speed": ("أعلى سرعة", "Top speed"),
    "ascent": ("صعود", "Ascent"),
    "descent": ("نزول", "Descent"),
    "elevation_profile": ("مقطع الارتفاع", "Elevation profile"),
    "track_safety_note": ("مسار سجلته أنت، وليس ضماناً بأن الطريق سالك اليوم.", "A track you recorded, not a promise the way is passable today."),
    "back_along_track": ("ارجع على هذا المسار", "Back along this track"),
    "export_gpx": ("صدّر GPX", "Export GPX"),
    "delete_track_title": ("حذف المسار؟", "Delete this track?"),
    "delete_track_body": ("لا يمكن استعادته بعد الحذف.", "It can't be recovered."),
    # Packs
    "map_packs": ("خرائط المناطق", "Map packs"),
    "packs_intro": ("كل منطقة حزمة تُنزّل مرة واحدة: الخريطة، أسماء الأماكن، والتضاريس. تعمل كلها دون اتصال.",
                    "Each region downloads once: the map, place names and terrain. All of it works offline."),
    "loading_catalog": ("نحمّل قائمة المناطق…", "Loading regions…"),
    "catalog_unavailable": ("تعذر تحميل قائمة المناطق", "Couldn't load the regions"),
    "catalog_unavailable_body": ("تحتاج اتصالاً لتنزيل الخرائط. الخرائط المنزّلة تعمل دون اتصال.",
                                 "Downloading maps needs a connection. Maps you have already work offline."),
    "you_are_here": ("أنت هنا", "You're here"),
    "downloaded": ("منزّلة", "Downloaded"),
    "download": ("نزّل", "Download"),
    "complete_download": ("أكمل التنزيل", "Finish download"),
    "check_for_update": ("تحقق من تحديث", "Check for update"),
    "downloading_progress": ("%1$s من %2$s", "%1$s of %2$s"),
    "download_failed": ("فشل تنزيل جزء من الحزمة. اضغط أكمل التنزيل.", "Part of the pack failed. Press Finish download."),
    "not_enough_space": ("لا توجد مساحة كافية على الجهاز لهذه المنطقة.", "Not enough storage on the device for this region."),
    "region_ready_title": ("خريطة %1$s جاهزة", "%1$s map is ready"),
    "region_ready_body": ("تعمل الآن دون اتصال، حتى في وضع الطيران.", "It now works offline, even in airplane mode."),
    "region_no_longer_listed": ("لم تعد في القائمة؛ احذفها لتوفير المساحة", "No longer listed; delete it to free space"),
    "ready_offline": ("جاهزة دون اتصال", "Ready offline"),
    "open_map": ("افتح الخريطة", "Open the map"),
    "update": ("حدّث", "Update"),
    "downloading_maps": ("تنزيل الخرائط", "Downloading maps"),
    "attributions": ("مصادر البيانات", "Data sources"),
    "map_offer_offline": ("تفاصيل هذه المنطقة ليست على جهازك بعد.", "This area's detail isn't on your phone yet."),
    "map_offer_preview": ("تراها الآن عبر الإنترنت، ولن تظهر دون اتصال حتى تنزّلها.",
                          "You're seeing it online. It won't show without a connection until you download it."),
    "online_preview": ("معاينة عبر الإنترنت", "Online preview"),
    "open_in_other_app": ("افتح في تطبيق آخر", "Open in another app"),
    "download_size": ("نزّل (%1$s)", "Download (%1$s)"),
    "layer_online_preview": ("معاينة المناطق غير المنزّلة", "Preview regions not downloaded"),
    "layer_online_preview_note": ("عند الاتصال فقط. تستهلك البيانات ولا تُحفظ دون اتصال.",
                                  "Only when online. Uses data and isn't saved for offline use."),
    "catalog_version": ("إصدار البيانات %1$s", "Data version %1$s"),
    # Settings
    "language": ("اللغة", "Language"),
    "follow_device": ("لغة الجهاز", "Device language"),
    "coordinate_format": ("صيغة الإحداثيات", "Coordinate format"),
    "off_track_alert": ("التنبيه عند الخروج عن المسار", "Off-track alert"),
    "meters_n": ("%1$s م", "%1$s m"),
    "keep_screen_on": ("أبقِ الشاشة مضاءة", "Keep the screen on"),
    "keep_screen_on_body": ("أثناء فتح التطبيق فقط", "Only while the app is open"),
    "safety": ("السلامة", "Safety"),
    "safety_body": ("بادية أداة مساعدة. لا يضمن أي درب أو مسار أو نقطة أن الطريق سالك أو آمن. أخبر أحداً بخطتك، واحمل ماءً ووقوداً إضافيين.",
                    "Badiya is an aid. No track, route or point means the way is passable or safe. Tell someone your plan and carry extra water and fuel."),
    "privacy_body": ("موقعك ومساراتك تبقى على جهازك. لا حساب ولا تتبع ولا إعلانات.",
                     "Your location and tracks stay on your phone. No account, no tracking, no ads."),
    "version_x": ("الإصدار %1$s", "Version %1$s"),
    # Onboarding
    "onb_title_1": ("بوصلتك في البر", "Your compass in the desert"),
    "onb_body_1": ("خريطة ومسارات وتقويم الأنواء، تعمل كلها دون تغطية. بادية أداة مساعدة، ولا يعني أي درب فيها أن الطريق سالك أو آمن.",
                   "Maps, tracks and the anwa' calendar, all without coverage. Badiya is an aid: no track in it means the way is passable or safe."),
    "onb_understood": ("فهمت، لنبدأ", "Understood, let's start"),
    "onb_title_2": ("نحتاج موقعك", "We need your location"),
    "onb_body_2": ("لنعرض مكانك ونسجل مسارك ونحسب القبلة ومواقيت الصلاة. يبقى موقعك على جهازك ولا يُرسل لأي جهة.",
                   "To show where you are, record your track and work out qibla and prayer times. It stays on your phone."),
    "allow_location": ("اسمح بالموقع", "Allow location"),
    "onb_title_3": ("نزّل خريطة منطقتك", "Download your region"),
    "onb_body_3": ("مرة واحدة وأنت على الشبكة، وبعدها تعمل الخريطة في البر دون أي اتصال.",
                   "Once while you're connected; after that the map works in the desert with no connection."),
}

PLURALS = {
    "stops": ({"zero": "لا وقفات", "one": "وقفة واحدة", "two": "وقفتان", "few": "%1$s وقفات", "many": "%1$s وقفة", "other": "%1$s وقفة"},
              {"one": "%1$s stop", "other": "%1$s stops"}),
}


def xml(lang_index: int) -> str:
    def esc(v: str) -> str:
        v = escape(v).replace("'", "\\'").replace('"', '\\"').replace("\n", "\\n")
        # Android trims leading and trailing spaces unless the value is quoted ("، " must keep its space).
        return f'"{v}"' if v != v.strip(" ") else v
    lines = ['<?xml version="1.0" encoding="utf-8"?>', "<!-- Generated by tools/strings.py. Edit that file, not this one. -->", "<resources>"]
    for k, v in S.items():
        attr = ' formatted="false"' if "%%" in v[lang_index] and "%1" not in v[lang_index] else ""
        lines.append(f'    <string name="{k}"{attr}>{esc(v[lang_index])}</string>')
    for k, v in PLURALS.items():
        lines.append(f'    <plurals name="{k}">')
        for q, t in v[lang_index].items():
            lines.append(f'        <item quantity="{q}">{esc(t)}</item>')
        lines.append("    </plurals>")
    lines.append("</resources>\n")
    return "\n".join(lines)


def ios_strings(lang_index: int) -> str:
    out = ["/* Generated by tools/strings.py. Edit that file, not this one. */"]
    for k, v in S.items():
        t = v[lang_index].replace("%1$d", "%1$ld").replace("%1$s", "%1$@").replace("%2$s", "%2$@").replace("%3$s", "%3$@")
        t = t.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n")
        out.append(f'"{k}" = "{t}";')
    for k, v in PLURALS.items():
        out.append(f'"{k}" = "{v[lang_index]["other"].replace("%1$s", "%lld")}";')
    return "\n".join(out) + "\n"


if __name__ == "__main__":
    root = Path(__file__).resolve().parent.parent / "androidApp/src/main/res"
    (root / "values").mkdir(parents=True, exist_ok=True)
    (root / "values-ar").mkdir(parents=True, exist_ok=True)
    (root / "values-ar/strings.xml").write_text(xml(0), encoding="utf-8")
    (root / "values/strings.xml").write_text(xml(1), encoding="utf-8")
    ios = Path(__file__).resolve().parent.parent / "iosApp/Badiya"
    for code, i in (("ar", 0), ("en", 1)):
        (ios / f"{code}.lproj").mkdir(parents=True, exist_ok=True)
        (ios / f"{code}.lproj/Localizable.strings").write_text(ios_strings(i), encoding="utf-8")
    print(f"{len(S)} strings, {len(PLURALS)} plurals")
