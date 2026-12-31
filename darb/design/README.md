<div dir="rtl">

# شكل شاشة «دروب» الرئيسة

في هذا المجلد ثلاثة أشياء: الأشكال الخمسة التي عُرضت أول مرة على هيكل واحد، وما ترسمه البرامج من صور للشكلين اللذين اختيرا منها وصارا في التطبيق: **«المدينة» و«تيتانيوم»**، وما يصنع فيديو التعريف.

## الأشكال الخمسة المقترحة

المدينة ليلًا، والشمسة، وتيتانيوم، وحرير، ولؤلؤ.
**هذه رسوم تصميم على الحاسوب، وليست لقطات من التطبيق.** الأسماء والأرقام والخريطة فيها أمثلة.

![الأشكال الخمسة](looks.webp)

## الهيكل

ترتيب الأقسام مأخوذ من شكل Arco في [StradaOS](https://github.com/lordnordic-debug/StradaOS) (رخصة GPL-3.0):
شريط أقسام على الجانب، والوقت أعلى الشاشة، وعدّاد السرعة في الوسط، وتحته بطاقتان ثم المشغّل، وعمود بطاقات في الجهة المقابلة.
أما الخلفيات والعدّادات والألوان فمرسومة هنا من الصفر، ولم يُنقل شيء من رسوم StradaOS ولا من شيفرته.
وأماكن القطع في التطبيق مكتوبة في [`Plan.kt`](../app/src/main/java/app/darb/car/ui/cockpit/Plan.kt)، وألوان كل شكل وصوره في [`Look.kt`](../app/src/main/java/app/darb/car/ui/cockpit/Look.kt).

| ما في StradaOS | ما يقابله هنا |
|---|---|
| شريط التطبيقات | الرئيسة، القرآن، المكتبة، الخرائط، الهاتف، التطبيقات، المساعد (في الأشكال الخمسة المقترحة كانت الأقسام أكثر من ذلك) |
| بطاقتا الصيانة | «تابع من حيث وقفت» |
| بطاقة أندرويد أوتو وكاربلاي | الصلاة القادمة وأوقات اليوم |
| بطاقة الصوت | «مفضّلتك» |
| صورة السيارة | الخريطة والمنعطف القادم |

## صور الشكلين في التطبيق

لكل شكل صور لليل وصور للنهار، وكل صورة مرسومة حول منتصف العدّاد: عريضة للشاشات الممتدة، وطويلة للشاشات القائمة.

| الصور في `app/src/main/res/drawable-nodpi` | ما يرسمها |
|---|---|
| `darb_city_*` خلفية المدينة | `city.py` |
| `darb_titan_*` لوح المعدن، و`darb_dial_*` وجه العدّاد مطفأً ومضاءً | `titan.py` |
| `darb_trail_*` ضوء العدّاد في «المدينة» | `trail.py` |
| `darb_town_*` الخريطة حين لا يعمل تطبيق خرائط | `town.html` و`map.js` |
| `ic_launcher*` و`ic_notification`: أيقونة التطبيق، زر تشغيل السيارة وعليه الاسم (في مجلدات `mipmap` و`drawable`) | `icon/icon.html` و`icon/icon.py` |
| `darb_photo_*` أغلفة المكتبة: صور فوتوغرافية من Unsplash، عدا غلاف الراديو فمن `tuner.py` | `photos.py` |

الصور الفوتوغرافية لا تتبع رخصة هذا المشروع، بل [رخصة Unsplash](https://unsplash.com/license). وعناوينها في [`Photographs-NOTICE.txt`](../app/src/main/assets/licenses/Photographs-NOTICE.txt).

</div>

```sh
PY3D=/path/to/python3.11 PY2D=/path/to/python ./plates.sh              # every picture of the two looks, then packs them into the app
PY3D=/path/to/python3.11 PY2D=/path/to/python ./plates.sh 1.25 40 dial # only the pictures whose name holds "dial"
PY2D=/path/to/python; $PY2D photos.py                                  # only the covers' photographs
PY2D=/path/to/python; $PY2D icon/icon.py                               # the app's icon (needs fonttools too)
```

<div dir="rtl">

## إعادة رسم الأشكال الخمسة

</div>

```sh
PY3D=/path/to/python3.11 PY2D=/path/to/python ./make.sh          # 1920 px, 32 samples
PY3D=/path/to/python3.11 PY2D=/path/to/python ./make.sh 480 6    # a quick look
```

- `PY3D`: Python 3.11 with `bpy==4.5.18`, `numpy<2`, `shapely`
- `PY2D`: Python with `numpy`, `scipy`, `opencv-python-headless`
- Node with Playwright and Chromium

<div dir="rtl">

- `city.py` و`shamsa.py` و`titan.py` و`silk.py` و`pearl.py` و`cover.py`: مشاهد الخلفيات والعدّادات والغلاف في Blender.
- `girih.py`: شبكات النجوم الهندسية. و`post.py`: اللمسة الأخيرة على الصور.
- `ui.js` هو الهيكل المشترك، ولكل شكل صفحة `.html` فيها ألوانه وعدّاده.
- الخطان Alexandria وReem Kufi من Google Fonts برخصة SIL Open Font License، ويجلبهما `fonts.py` ولا يُحفظان هنا.

</div>

<div dir="rtl">

## الفيديو

في `film/` ما يصنع فيديو التعريف كله، من أوله إلى آخره. **ليس فيه تصوير لسيارة حقيقية ولا لهاتف حقيقي.**

- شاشات السيارة والهاتف من كود التطبيق نفسه: يرسمها [`Film.kt`](../app/src/mockups/java/app/darb/car/Film.kt) صورة بعد صورة، ثلاثين في الثانية، وهي تُلمس وتُسحب كما يفعل الإصبع.
- `cabin.py` و`places.py`: مقصورة سيارة عامة، ليست لسيارة بعينها، مرسومة في Blender من ثمانية مواضع، وكل ضوء فيها وحده.
- `stage.py` و`take.py`: المدينة خلف الزجاج، ووضع الشاشة والهاتف في المقصورة، وحركة الكاميرا والعدسة.
- `scenes.py` و`words.py` و`timeline.py`: المشاهد والنصوص والتوقيت.
- `drive.py` و`filmmap.js` و`map.html`: الخريطة التي تظهر في الفيديو، وهي مرسومة للتوضيح.
- `cues.py` و`sound.py`: الصوت، وهو محسوب كله وليس تسجيلًا لأحد. وليس فيه تلاوة، ويهدأ إلى صوت الطريق وحده في مشهدي الصلاة والقرآن.
- `steady.py`: يبحث عن ومضة أو قفزة بين كل صورتين متتاليتين.

</div>

```sh
PY=/path/to/python3.13 ./film/make.sh darb.mp4          # what it needs is written at its top
```
