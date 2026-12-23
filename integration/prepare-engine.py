#!/usr/bin/env python3
from pathlib import Path
import sys

repo = Path(sys.argv[1]).resolve()
gradle = repo / "app/build.gradle.kts"
strings = repo / "app/src/main/res/values/strings.xml"
activity = repo / "app/src/main/java/io/github/dovecoteescapee/byedpi/activities/MainActivity.kt"

text = gradle.read_text(encoding="utf-8")
text = text.replace('applicationId = "io.github.dovecoteescapee.byedpi"',
                    'applicationId = "com.byebyedpi.ultimate"')
text = text.replace('versionCode = 10', 'versionCode = 2')
text = text.replace('versionName = "1.2.0"', 'versionName = "1.1.0-alpha02"')
text = text.replace("""    buildFeatures {
        buildConfig = true
    }""", """    buildFeatures {
        buildConfig = true
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }""", 1)
text = text.replace('''    implementation("androidx.fragment:fragment-ktx:1.8.2")''', '''    implementation(platform("androidx.compose:compose-bom:2024.02.02"))
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.fragment:fragment-ktx:1.8.2")''', 1)
gradle.write_text(text, encoding="utf-8")

s = strings.read_text(encoding="utf-8")
s = s.replace('<string name="app_name">ByeDPI</string>',
              '<string name="app_name">ByeByeDPI Ultimate</string>')
s = s.replace('<string name="notification_title">ByeDPI</string>',
              '<string name="notification_title">ByeByeDPI Ultimate</string>')
strings.write_text(s, encoding="utf-8")

target = repo / "app/src/main/java/io/github/dovecoteescapee/byedpi/activities/MainActivity.kt"
target.write_text((Path(__file__).parent / "UltimateMainActivity.kt").read_text(encoding="utf-8"), encoding="utf-8")
print("Engine project prepared:", repo)
