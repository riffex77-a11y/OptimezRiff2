package com.optimez.riff

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private var BG = Color.parseColor("#080B12")
    private var CARD = Color.parseColor("#111827")
    private var TILE = Color.parseColor("#182235")
    private var LINE = Color.parseColor("#29364B")
    private var RED = Color.parseColor("#FF365D")
    private val DIM = Color.parseColor("#96999F")
    private val SOFT = Color.parseColor("#C4C5C7")
    private val GREEN = Color.parseColor("#3DDC97")
    private val AMBER = Color.parseColor("#FFA93B")

    // header
    private lateinit var pillDot: View
    private lateinit var pillTv: TextView

    // v8: penyetelan (dulu halaman BOOST, kini digabung ke halaman GAME)
    private lateinit var profChips: Chips
    private lateinit var profDescTv: TextView
    private lateinit var touchChips: Chips
    private lateinit var hzChips: Chips
    private lateinit var toolTv: TextView
    private lateinit var histTv: TextView

    // game page
    private lateinit var hzNowTv: TextView
    private var pendingLaunch: String? = null
    private lateinit var gsBox: View
    private lateinit var gsHead: View
    private val tileSyncs = ArrayList<() -> Unit>()

    // v9: profil performa 1 ketukan (mengatur mode pembersihan, refresh rate, dan sentuhan sekaligus)
    private class Opt(val icon: String, val name: String, val key: String, val def: Boolean)
    private val profNames = Prof.names
    private val profMode = Prof.mode
    private val profHz = Prof.hz
    private val profTp = Prof.tp
    private val profDesc = Prof.desc
    private lateinit var permOverlay: TextView
    private lateinit var permUsage: TextView
    private lateinit var permShizuku: TextView
    private lateinit var countTv: TextView
    private lateinit var listHolder: LinearLayout


    // v7: pengenalan, izin, status Game Space
    private lateinit var permBanner: LinearLayout
    private lateinit var bannerTv: TextView
    private lateinit var bannerStepsTv: TextView
    private lateinit var onboard: View
    private lateinit var obOverlaySt: TextView
    private lateinit var obUsageSt: TextView
    private lateinit var obNotifSt: TextView
    private lateinit var obBattSt: TextView
