#!/usr/bin/env python3
from pathlib import Path
import shutil
import sys

repo = Path(sys.argv[1]).resolve()
gradle = repo / "app/build.gradle.kts"
strings = repo / "app/src/main/res/values/strings.xml"
activity_source = Path(__file__).parent / "UltimateMainActivity.kt"
activity_target = repo / "app/src/main/java/io/github/dovecoteescapee/byedpi/activities/MainActivity.kt"

text = gradle.read_text(encoding="utf-8")
text = text.replace('applicationId = "io.github.dovecoteescapee.byedpi"',
                    'applicationId = "com.byebyedpi.ultimate"')
text = text.replace('versionCode = 10', 'versionCode = 2')
text = text.replace('versionName = "1.2.0"', 'versionName = "1.1.0-alpha02"')

old_build = "    buildFeatures {\n        buildConfig = true\n    }"
new_build = (
    "    buildFeatures {\n        buildConfig = true\n        compose = true\n"
    "    }\n\n    composeOptions {\n        kotlinCompilerExtensionVersion = \"1.5.8\"\n    }"
)
text = text.replace(old_build, new_build, 1)

old_dep = '    implementation("androidx.fragment:fragment-ktx:1.8.2")'
new_dep = "\n".join([
    '    implementation(platform("androidx.compose:compose-bom:2024.02.02"))',
    '    implementation("androidx.activity:activity-compose:1.8.2")',
    '    implementation("androidx.compose.ui:ui")',
    '    implementation("androidx.compose.ui:ui-tooling-preview")',
    '    implementation("androidx.compose.material3:material3")',
    '    implementation("androidx.compose.material:material-icons-extended")',
    '',
    '    implementation("androidx.fragment:fragment-ktx:1.8.2")'
])
text = text.replace(old_dep, new_dep, 1)
gradle.write_text(text, encoding="utf-8")

s = strings.read_text(encoding="utf-8")
s = s.replace('<string name="app_name">ByeDPI</string>',
              '<string name="app_name">ByeByeDPI Ultimate</string>')
s = s.replace('<string name="notification_title">ByeDPI</string>',
              '<string name="notification_title">ByeByeDPI Ultimate</string>')
strings.write_text(s, encoding="utf-8")

activity = activity_source.read_text(encoding="utf-8")
old_function = """private fun makeCandidates(): List<Candidate> {
    val positions = listOf("1", "2", "3", "5", "7", "9", "11", "13", "1+s", "3+s", "5+s", "1+h", "3+h")
    val generated = linkedSetOf<String>()
    for (p in positions) generated += "--split $p"
    for (p in positions) generated += "--disorder $p"
    for (p in positions) generated += "--tlsrec $p"
    for (p in positions) generated += "--oob $p"
    for (p in positions) generated += "--disoob $p"
    for (p in positions) generated += "--fake $p --ttl 8"
    for (p in positions) generated += "--split $p --disorder ${if (p.endsWith("+s")) "5+s" else "5"}"
    for (p in positions) generated += "--auto=torst --timeout 3 --tlsrec $p"
    // Stable additional valid variations; no profile presets are exposed to the user.
    for (p in positions) generated += "--round 1 --split $p"
    for (p in positions) generated += "--proto tls --tlsrec $p"
    return generated.take(100).map { Candidate(it) }
}"""
new_function = """private fun makeCandidates(context: Context): List<Candidate> {
    // Exact strategy lines from the original ByeByeDPI proxytest_strategies.list.
    // Keep their order and substitute {sni} in the same way as the original app.
    val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    val sni = prefs.getString("byedpi_proxytest_sni", "google.com")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: "google.com"
    val strategyText = context.assets.open("proxytest_strategies.list")
        .bufferedReader()
        .use { it.readText() }
    val lines = strategyText.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toList()
    require(lines.size == 60) {
        "Ожидалось 60 оригинальных стратегий ByeByeDPI, найдено: ${lines.size}"
    }
    return lines.map { line ->
        Candidate(line.replace("{sni}", "\\"$sni\\""))
    }
}"""
if old_function not in activity:
    raise SystemExit("ERROR: makeCandidates() block not found; source file may have changed.")
activity = activity.replace(old_function, new_function)
activity = activity.replace("makeCandidates()", "makeCandidates(this@MainActivity)")
activity = activity.replace("/100", "/60")
activity = activity.replace("100 комбинаций", "60 оригинальных стратегий")
activity = activity.replace("100 combinations", "60 original strategies")
activity = activity.replace("Проверены все 100 комбинаций", "Проверены все 60 оригинальных стратегий")
activity = activity.replace("Generate and test 60 original strategies", "Test 60 original strategies")
activity = activity.replace("Генерация и проверка 60 оригинальных стратегий", "Проверка 60 оригинальных стратегий")
activity = activity.replace("100 комбинаций · до 5 секунд на проверку каждой",
                            "60 оригинальных стратегий · до 5 секунд на проверку каждой")
if "makeCandidates(this@MainActivity)" not in activity or "/100" in activity or "100 комбинаций" in activity:
    raise SystemExit("ERROR: not all 100-strategy references were replaced.")
activity_target.parent.mkdir(parents=True, exist_ok=True)
activity_target.write_text(activity, encoding="utf-8")

strategies_source = Path(__file__).parent / "proxytest_strategies.list"
assets_dir = repo / "app/src/main/assets"
assets_dir.mkdir(parents=True, exist_ok=True)
shutil.copyfile(strategies_source, assets_dir / "proxytest_strategies.list")

print("Prepared project with 60 original ByeByeDPI strategies.")
