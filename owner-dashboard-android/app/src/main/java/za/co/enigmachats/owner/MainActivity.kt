package za.co.enigmachats.owner

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.*
import okhttp3.*
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private val gold = Color.rgb(232, 180, 65)
    private val bg = Color.rgb(10, 10, 13)
    private val panel = Color.rgb(25, 24, 27)
    private val muted = Color.rgb(180, 174, 160)
    private val apiKey = "AIzaSyAfBOVVTaZuWdlwG-Yd6vI5hOpQzmhzXJk"
    private val projectId = "enigma-42e91"
    private val functionsBase = "https://us-central1-enigma-42e91.cloudfunctions.net/"
    private val http = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build()
    private var idToken: String? = null
    private lateinit var root: LinearLayout
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        showLogin()
    }

    private fun base(title: String, subtitle: String? = null) {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
        }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(36))
            setBackgroundColor(bg)
        }
        scroll.addView(root)
        setContentView(scroll)
        text(root, "ENIGMA", 13f, gold, true)
        text(root, title, 27f, Color.WHITE, true)
        if (subtitle != null) text(root, subtitle, 14f, muted, false)
        status = TextView(this).apply {
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(10), 0, dp(12))
        }
        root.addView(status)
    }

    private fun showLogin() {
        base("Owner Dashboard", "Secure access for authorised ENIGMA owners")
        val email = field("Owner email address")
        val password = field("Password", true)
        button("SIGN IN") {
            val e = email.text.toString().trim()
            val p = password.text.toString()
            if (e.isBlank() || p.isBlank()) { message("Enter your email and password."); return@button }
            busy("Signing in securely…")
            val body = JSONObject().put("email", e).put("password", p).put("returnSecureToken", true)
            postJson("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$apiKey", body, null,
                { result ->
                    idToken = result.optString("idToken").takeIf { it.isNotBlank() }
                    if (idToken == null) {
                        message("Sign-in response did not contain an authentication token.")
                    } else verifyOwner()
                },
                { message("Sign-in failed: $it") })
        }
        text(root, "Access is checked by ENIGMA's server. Installing this app does not grant owner permissions.", 12f, muted, false)
    }

    private fun verifyOwner() {
        busy("Checking owner permissions…")
        call("getOwnerDashboardAccess", JSONObject(), {
            showDashboard()
        }, { error ->
            idToken = null
            showLogin()
            message("Owner access was not approved: $error")
        })
    }

    private fun showDashboard() {
        base("Owner Dashboard", "ENIGMA • CONTROL CENTRE")
        button("REFRESH DASHBOARD") { loadSummary { message(it) } }
        val summary = card("OVERVIEW")
        val stats = text(summary, "Loading dashboard figures…", 15f, Color.WHITE, true)
        button("LOOK UP USER") { showUserLookup() }
        button("GRANT MOOLA") { showGrantMoola() }
        button("MODERATOR LOCKDOWN") { showLockdown() }
        button("SIGN OUT") { idToken = null; showLogin() }
        loadSummary { stats.text = it }
    }

    private fun loadSummary(done: (String) -> Unit) {
        busy("Loading dashboard…")
        call("getOwnerDashboardSummary", JSONObject(), { value ->
            val users = value.opt("activeUsers")?.toString() ?: "—"
            val rooms = value.opt("chatrooms")?.toString() ?: "—"
            val moola = value.opt("totalMoola")?.toString()
            val display = "Registered user profiles: $users\nChatrooms: $rooms\nTotal Moola: ${if (moola == null || moola == "0") "Not calculated by the current summary function" else moola}"
            status.text = "Dashboard refreshed"
            done(display)
        }, { error ->
            status.text = "Could not refresh: $error"
            done("Dashboard data unavailable: $error")
        })
    }

    private fun showUserLookup() {
        base("User Lookup", "Find an ENIGMA account by its Firebase UID")
        val uid = field("Target user UID")
        button("LOOK UP") {
            val id = uid.text.toString().trim()
            if (id.isBlank()) { message("Enter a user UID."); return@button }
            busy("Looking up user…")
            call("getOwnerUserProfile", JSONObject().put("targetUid", id), { m ->
                message("UID: ${m.optString("uid", id)}\nName: ${m.optString("name", "—")}\nRole: ${m.optString("role", "—")}\nStatus: ${m.optString("status", "—")}")
            }, { message("Lookup failed: $it") })
        }
        button("BACK TO DASHBOARD") { showDashboard() }
    }

    private fun showGrantMoola() {
        base("Grant Moola", "This action changes a user's wallet balance and is audit-logged.")
        val uid = field("Target user UID")
        val amount = field("Amount (positive number)")
        val reason = field("Reason")
        button("REVIEW & GRANT MOOLA") {
            val id = uid.text.toString().trim()
            val value = amount.text.toString().toDoubleOrNull()
            val why = reason.text.toString().trim()
            if (id.isBlank() || value == null || value <= 0 || why.isBlank()) {
                message("Enter a UID, a positive amount and a reason."); return@button
            }
            android.app.AlertDialog.Builder(this).setTitle("Confirm Moola grant")
                .setMessage("Grant $value Moola to $id?\nReason: $why")
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("CONFIRM") { _, _ ->
                    busy("Submitting audited Moola grant…")
                    call("grantMoola", JSONObject().put("targetUid", id).put("amount", value).put("reason", why), {
                        message("Moola grant completed.")
                    }, { message("Grant failed: $it") })
                }.show()
        }
        button("BACK TO DASHBOARD") { showDashboard() }
    }

    private fun showLockdown() {
        base("Moderator Lockdown", "Use only when necessary. The server records the change.")
        val reason = field("Reason for this change")
        val toggle = Switch(this).apply {
            text = "Enable system lockdown"
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(0, dp(16), 0, dp(16))
        }
        root.addView(toggle)
        button("APPLY LOCKDOWN SETTING") {
            val why = reason.text.toString().trim()
            if (why.isBlank()) { message("Enter a reason."); return@button }
            val enabled = toggle.isChecked
            android.app.AlertDialog.Builder(this).setTitle("Confirm system setting")
                .setMessage("${if (enabled) "ENABLE" else "DISABLE"} lockdown?\nReason: $why")
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("CONFIRM") { _, _ ->
                    busy("Updating lockdown…")
                    call("toggleModeratorLockdown", JSONObject().put("isLockedDown", enabled).put("reason", why), {
                        message("Lockdown setting updated.")
                    }, { message("Update failed: $it") })
                }.show()
        }
        button("BACK TO DASHBOARD") { showDashboard() }
    }

    private fun call(name: String, data: JSONObject, success: (JSONObject) -> Unit, failure: (String) -> Unit) {
        val token = idToken
        if (token.isNullOrBlank()) { failure("Please sign in again."); return }
        postJson(functionsBase + name, JSONObject().put("data", data), token, success, failure)
    }

    private fun postJson(url: String, body: JSONObject, token: String?, success: (JSONObject) -> Unit, failure: (String) -> Unit) {
        val requestBuilder = Request.Builder().url(url)
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (token != null) requestBuilder.header("Authorization", "Bearer $token")
        http.newCall(requestBuilder.build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread { failure(e.localizedMessage ?: "Network error") }
            }
            override fun onResponse(call: Call, response: Response) {
                val raw = response.body?.string().orEmpty()
                val parsed = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
                runOnUiThread {
                    if (!response.isSuccessful) {
                        val msg = parsed.optJSONObject("error")?.optString("message")
                            ?: parsed.optString("error", "Request failed (${response.code})")
                        failure(msg)
                    } else {
                        val payload = parsed.optJSONObject("result") ?: parsed.optJSONObject("data") ?: parsed
                        success(payload)
                    }
                }
            }
        })
    }

    private fun card(title: String): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setBackgroundColor(panel)
        }
        root.addView(box, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12); bottomMargin = dp(14) })
        text(box, title, 12f, gold, true)
        return box
    }

    private fun field(hintText: String, secret: Boolean = false): EditText {
        val input = EditText(this).apply {
            hint = hintText
            setHintTextColor(muted)
            setTextColor(Color.WHITE)
            textSize = 15f
            setSingleLine(true)
            inputType = if (secret) 129 else if (hintText.contains("Amount")) 8194 else 1
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundColor(panel)
        }
        root.addView(input, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(8); bottomMargin = dp(8) })
        return input
    }

    private fun button(label: String, action: () -> Unit) {
        val b = Button(this).apply {
            text = label
            textSize = 13f
            setTextColor(bg)
            setBackgroundColor(gold)
            isAllCaps = false
            setOnClickListener { hideKeyboard(); action() }
        }
        root.addView(b, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(7); bottomMargin = dp(7) })
    }

    private fun text(parent: LinearLayout, value: String, size: Float, color: Int, bold: Boolean): TextView {
        val t = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(5), 0, dp(5))
        }
        parent.addView(t)
        return t
    }

    private fun busy(value: String) { status.text = value }
    private fun message(value: String) {
        status.text = value
        Toast.makeText(this, value, Toast.LENGTH_LONG).show()
    }
    private fun hideKeyboard() {
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(root.windowToken, 0)
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
