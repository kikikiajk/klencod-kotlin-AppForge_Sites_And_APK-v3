package com.appforge.ide

object Templates {

    fun slugify(input: String): String {
        val s = input.lowercase()
            .replace(Regex("[^a-z0-9_-]"), "-")
            .replace(Regex("-+"), "-")
            .trim('-')
        return s.ifBlank { "proj-${System.currentTimeMillis() % 10000}" }
    }

    fun newProject(name: String, kind: ProjectKind): AppProject {
        val title = name.ifBlank { "مشروع" }
        val slug = slugify(title)
        val files = when (kind) {
            ProjectKind.HTML_SITE -> mutableListOf(
                ProjectEntry("index.html", sampleHtml(title))
            )
            ProjectKind.HTML_APK -> htmlApkProject(title, slug)
            ProjectKind.KOTLIN_APK -> kotlinApkProject(title, slug)
            ProjectKind.JAVA_APK -> javaApkProject(title, slug)
            ProjectKind.FLUTTER_APK -> flutterApkProject(title, slug)
        }
        return AppProject(
            id = System.currentTimeMillis().toString(),
            name = title,
            slug = slug,
            kind = kind,
            files = files
        )
    }

    fun sampleHtml(title: String): String = """
<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$title</title>
  <style>
    body { font-family: sans-serif; background: #121212; color: #fff; text-align: center; padding: 40px 16px; }
    .card { max-width: 520px; margin: auto; background: #1e1e1e; padding: 24px; border-radius: 12px; }
    button { background: #7c4dff; color: #fff; border: 0; padding: 10px 20px; border-radius: 8px; cursor: pointer; }
  </style>
</head>
<body>
  <div class="card">
    <h1>$title</h1>
    <p>صفحة HTML عبر AppForge</p>
    <button onclick="alert('تم!')">تجربة</button>
  </div>
</body>
</html>
    """.trimIndent()

    private fun htmlApkProject(appName: String, slug: String): MutableList<ProjectEntry> {
        val pkg = "com.appforge.${slug.replace("-", "_")}"
        val pkgDir = pkg.replace(".", "/")
        return mutableListOf(
            ProjectEntry("app/src/main/assets/index.html", sampleHtml(appName)),
            ProjectEntry(
                "app/src/main/java/$pkgDir/MainActivity.java",
                """
package $pkg;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WebView wv = new WebView(this);
        wv.getSettings().setJavaScriptEnabled(true);
        wv.getSettings().setDomStorageEnabled(true);
        wv.setWebViewClient(new WebViewClient());
        wv.loadUrl("file:///android_asset/index.html");
        setContentView(wv);
    }
}
                """.trimIndent()
            ),
            ProjectEntry("app/src/main/AndroidManifest.xml", manifestXml(pkg, appName)),
            ProjectEntry("app/build.gradle", javaAppGradle(pkg)),
            ProjectEntry("build.gradle", javaRootGradle()),
            ProjectEntry("settings.gradle", """include ':app'
rootProject.name = "$appName"""".trimIndent()),
            ProjectEntry(".github/workflows/build.yml", gradleWorkflow(appName))
        )
    }

    private fun kotlinApkProject(appName: String, slug: String): MutableList<ProjectEntry> {
        val pkg = "com.appforge.${slug.replace("-", "_")}"
        val pkgDir = pkg.replace(".", "/")
        return mutableListOf(
            ProjectEntry(
                "app/src/main/java/$pkgDir/MainActivity.kt",
                """
package $pkg

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = TextView(this)
        tv.text = "$appName"
        tv.textSize = 22f
        setContentView(tv)
    }
}
                """.trimIndent()
            ),
            ProjectEntry("app/src/main/AndroidManifest.xml", manifestXml(pkg, appName)),
            ProjectEntry("app/build.gradle", kotlinAppGradle(pkg)),
            ProjectEntry("build.gradle", kotlinRootGradle()),
            ProjectEntry("settings.gradle", """include ':app'
rootProject.name = "$appName"""".trimIndent()),
            ProjectEntry(".github/workflows/build.yml", gradleWorkflow(appName))
        )
    }

    private fun javaApkProject(appName: String, slug: String): MutableList<ProjectEntry> {
        val pkg = "com.appforge.${slug.replace("-", "_")}"
        val pkgDir = pkg.replace(".", "/")
        return mutableListOf(
            ProjectEntry(
                "app/src/main/java/$pkgDir/MainActivity.java",
                """
package $pkg;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView tv = new TextView(this);
        tv.setText("$appName");
        tv.setTextSize(22f);
        setContentView(tv);
    }
}
                """.trimIndent()
            ),
            ProjectEntry("app/src/main/AndroidManifest.xml", manifestXml(pkg, appName)),
            ProjectEntry("app/build.gradle", javaAppGradle(pkg)),
            ProjectEntry("build.gradle", javaRootGradle()),
            ProjectEntry("settings.gradle", """include ':app'
rootProject.name = "$appName"""".trimIndent()),
            ProjectEntry(".github/workflows/build.yml", gradleWorkflow(appName))
        )
    }

    private fun flutterApkProject(appName: String, slug: String): MutableList<ProjectEntry> {
        val pkgName = slug.replace("-", "_")
        return mutableListOf(
            ProjectEntry(
                "lib/main.dart",
                """
import 'package:flutter/material.dart';

void main() => runApp(MaterialApp(home: Scaffold(body: Center(child: Text('$appName')))));
                """.trimIndent()
            ),
            ProjectEntry(
                "pubspec.yaml",
                """
name: $pkgName
environment:
  sdk: '>=3.2.0 <4.0.0'
dependencies:
  flutter:
    sdk: flutter
                """.trimIndent()
            ),
            ProjectEntry(
                ".github/workflows/build.yml",
                """
name: Build Flutter APK
on:
  push:
    branches: [ main ]
  workflow_dispatch:
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: subosito/flutter-action@v2
        with:
          channel: 'stable'
      - run: flutter create --platforms=android .
      - run: flutter build apk --debug
      - uses: actions/upload-artifact@v4
        with:
          name: $slug-apk
          path: build/app/outputs/flutter-apk/app-debug.apk
                """.trimIndent()
            )
        )
    }

    private fun manifestXml(pkg: String, appName: String): String = """
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$pkg">
    <uses-permission android:name="android.permission.INTERNET" />
    <application
        android:label="$appName"
        android:usesCleartextTraffic="true"
        android:theme="@style/Theme.AppCompat.NoActionBar">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
    """.trimIndent()

    private fun javaRootGradle(): String = """
buildscript {
    repositories { google(); mavenCentral() }
    dependencies { classpath 'com.android.tools.build:gradle:8.2.2' }
}
allprojects {
    repositories { google(); mavenCentral() }
}
    """.trimIndent()

    private fun kotlinRootGradle(): String = """
buildscript {
    repositories { google(); mavenCentral() }
    dependencies {
        classpath 'com.android.tools.build:gradle:8.2.2'
        classpath 'org.jetbrains.kotlin:kotlin-gradle-plugin:1.9.22'
    }
}
allprojects {
    repositories { google(); mavenCentral() }
}
    """.trimIndent()

    private fun javaAppGradle(pkg: String): String = """
apply plugin: 'com.android.application'
android {
    namespace '$pkg'
    compileSdk 34
    defaultConfig {
        applicationId "$pkg"
        minSdk 21
        targetSdk 34
        versionCode 1
        versionName "1.0"
    }
}
dependencies {
    implementation 'androidx.appcompat:appcompat:1.6.1'
}
    """.trimIndent()

    private fun kotlinAppGradle(pkg: String): String = """
apply plugin: 'com.android.application'
apply plugin: 'kotlin-android'
android {
    namespace '$pkg'
    compileSdk 34
    defaultConfig {
        applicationId "$pkg"
        minSdk 21
        targetSdk 34
        versionCode 1
        versionName "1.0"
    }
    kotlinOptions { jvmTarget = '17' }
}
dependencies {
    implementation 'androidx.appcompat:appcompat:1.6.1'
}
    """.trimIndent()

    private fun gradleWorkflow(appName: String): String = """
name: Build APK
on:
  push:
    branches: [ main ]
  workflow_dispatch:
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          java-version: '17'
          distribution: 'temurin'
      - uses: gradle/actions/setup-gradle@v3
      - run: gradle assembleDebug --stacktrace
      - uses: actions/upload-artifact@v4
        with:
          name: ${slugify(appName)}-apk
          path: app/build/outputs/apk/debug/*.apk
    """.trimIndent()
}
