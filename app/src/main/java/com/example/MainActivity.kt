package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.KrikSkorDatabase
import com.example.data.repository.KrikSkorRepository
import com.example.ui.navigation.AppNavigation
import com.example.ui.theme.KrikSkorTheme
import com.example.ui.theme.WicketRed
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import java.io.PrintWriter
import java.io.StringWriter

import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
  private var initializationError: Throwable? = null
  private var repository: KrikSkorRepository? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        try {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            val stackTraceString = sw.toString()
            getSharedPreferences("crash_reports", MODE_PRIVATE).edit()
                .putString("last_crash", stackTraceString)
                .commit()
        } catch (e: Throwable) {
            e.printStackTrace()
        }
        defaultHandler?.uncaughtException(thread, throwable)
    }

    super.onCreate(savedInstanceState)
    
    try {
        if (FirebaseApp.getApps(this).isEmpty()) {
            val options = FirebaseOptions.Builder()
                .setApplicationId("1:1234567890:android:321abc")
                .setProjectId("krikscor-dummy")
                .setDatabaseUrl("https://krikscor-dummy-default-rtdb.firebaseio.com")
                .setApiKey("dummy_api_key_for_firebase_so_it_does_not_crash")
                .build()
            FirebaseApp.initializeApp(this, options)
        }
    } catch (e: Throwable) {
        e.printStackTrace()
    }

    try {
        // Manual DI setup
        val database = KrikSkorDatabase.getDatabase(applicationContext)
        repository = KrikSkorRepository(
            playerDao = database.playerDao(),
            matchDao = database.matchDao(),
            ballDeliveryDao = database.ballDeliveryDao(),
            analyticsDao = database.analyticsDao()
        )
    } catch (t: Throwable) {
        t.printStackTrace()
        initializationError = t
    }

    enableEdgeToEdge()
    setContent {
      KrikSkorTheme {
        val prefs = remember { getSharedPreferences("crash_reports", MODE_PRIVATE) }
        var crashReport by remember { mutableStateOf(prefs.getString("last_crash", null)) }

        val repo = repository
        val err = initializationError

        if (crashReport != null) {
            CrashReportScreen(
                stackTrace = crashReport!!,
                onDismiss = {
                    prefs.edit().remove("last_crash").apply()
                    crashReport = null
                },
                onResetDatabase = {
                    try {
                        prefs.edit().remove("last_crash").commit()
                        applicationContext.deleteDatabase("krikskor_database")
                        // Gracefully restart activity
                        val restartIntent = intent
                        finish()
                        startActivity(restartIntent)
                    } catch (e: Throwable) {
                        e.printStackTrace()
                    }
                }
            )
        } else if (err != null || repo == null) {
            InitializationErrorScreen(
                error = err ?: Exception("Unknown initialization error: repository is null"),
                onResetDatabase = {
                    try {
                        applicationContext.deleteDatabase("krikskor_database")
                        // Gracefully restart activity
                        val restartIntent = intent
                        finish()
                        startActivity(restartIntent)
                    } catch (e: Throwable) {
                        e.printStackTrace()
                    }
                }
            )
        } else {
            AppNavigation(repo)
        }
      }
    }
  }
}

@Composable
fun InitializationErrorScreen(error: Throwable, onResetDatabase: () -> Unit) {
    val scrollState = rememberScrollState()
    
    val sw = StringWriter()
    error.printStackTrace(PrintWriter(sw))
    val stackTraceString = sw.toString()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "⚠️",
                fontSize = 64.sp,
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "KrikScor Recovery Mode",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = "The application database failed to initialize. If you recently updated the app, this could be due to a schema mismatch.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.LightGray,
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Stack Trace Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 250.dp)
                    .border(1.dp, WicketRed.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                color = Color.Black,
                shape = RoundedCornerShape(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stackTraceString,
                        color = WicketRed,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Button(
                onClick = onResetDatabase,
                colors = ButtonDefaults.buttonColors(
                    containerColor = WicketRed,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Factory Reset Database & Restart",
                    fontWeight = FontWeight.Bold
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Text(
                text = "Warning: resetting the database will erase any current local scorecards.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun CrashReportScreen(stackTrace: String, onDismiss: () -> Unit, onResetDatabase: () -> Unit) {
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "⚡",
                fontSize = 64.sp,
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "KrikScor App Crash",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = "The application crashed unexpectedly. See details below:",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.LightGray,
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Stack Trace Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 250.dp)
                    .border(1.dp, WicketRed.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                color = Color.Black,
                shape = RoundedCornerShape(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stackTrace,
                        color = WicketRed,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF00C853),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Clear & Continue",
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onResetDatabase,
                colors = ButtonDefaults.buttonColors(
                    containerColor = WicketRed,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Factory Reset Database & Restart",
                    fontWeight = FontWeight.Bold
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Text(
                text = "Warning: resetting the database will erase any current local scorecards.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
        }
    }
}

