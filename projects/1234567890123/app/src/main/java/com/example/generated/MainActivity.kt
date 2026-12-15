package com.example.generated
import android.app.Activity
import android.os.Bundle
import android.widget.TextView
class MainActivity : Activity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  setContentView(TextView(this).apply { text = "Generated APK build passed"; textSize = 22f })
 }
}
