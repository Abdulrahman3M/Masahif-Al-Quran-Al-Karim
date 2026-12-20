# المصاحف

تطبيق أندرويد للقراءة دون إنترنت. المعرّف com.abdulrahman.mushaf.v3. راجع [سجل الإصدارات](versioning/CHANGELOG.md) و[المصادر وحدود مطابقة الطبعات](versioning/0.0.1-alpha.3/notes.md) قبل التوزيع.

## البناء المحلي

توجد الشيفرة والموارد في [مجلد المصدر](src/main). استخدم Linux وJava 21 وAndroid SDK 35 وZip. عيّن TOOLS وANDROID_JAR وECJ حسب بيئتك، وحدد مجلدًا مؤقتًا خارجيًا عبر TMPDIR. استخدم مفتاح التوقيع المعتمد في private/Signing/mushaf3.p12 أو عيّن KEYSTORE، ومرّر كلمة المرور سرًا عبر PASS. شغّل bash build.sh.

ملفات التحقق خارج المشروع. شغّل verify3.py من مجلد الحزمة بعد البناء. لا تنشر ملفات التوقيع.
