package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppNotification
import com.example.data.model.ContentViewRecord
import com.example.data.model.MonetizationApplication
import com.example.data.model.Post
import com.example.data.model.ProductItem
import com.example.data.model.Reel
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.MonetizationRepository
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalIsDarkTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class StudioTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    DASHBOARD("Dashboard", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "studio_tab_dashboard"),
    CONTENT("Content", Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary, "studio_tab_content"),
    ANALYTICS("Analytics", Icons.Rounded.BarChart, Icons.Outlined.BarChart, "studio_tab_analytics"),
    COMMUNITY("Community", Icons.Rounded.Forum, Icons.Outlined.Forum, "studio_tab_community"),
    EARN("Earn", Icons.Rounded.MonetizationOn, Icons.Outlined.MonetizationOn, "studio_tab_earn")
}

@Composable
fun EarnDashboardScreen(
    myProfile: UserProfile,
    validViews90d: Long,
    validViewRecords: List<ContentViewRecord> = emptyList(),
    lastUpdatedMs: Long = System.currentTimeMillis(),
    myPosts: List<Post> = emptyList(),
    myReels: List<Reel> = emptyList(),
    notifications: List<AppNotification> = emptyList(),
    myApplication: MonetizationApplication?,
    productsState: UiState<List<ProductItem>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onApplyMonetization: () -> Unit,
    onOpenAddContent: () -> Unit,
    onDeletePost: (String) -> Unit = {},
    onDeleteReel: (String) -> Unit = {},
    onBuyInquiry: (ProductItem) -> Unit,
    onCreateProduct: (title: String, description: String, priceInr: Long, category: String, imageUrl: String) -> Unit,
    onShareProduct: (ProductItem) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    var activeTab by remember { mutableStateOf(StudioTab.EARN) }
    var showShopping by remember { mutableStateOf(false) }
    var showSellSheet by remember { mutableStateOf(false) }
    var lockedFeatureTitle by remember { mutableStateOf<String?>(null) }

    BackHandler {
        when {
            showShopping -> showShopping = false
            activeTab != StudioTab.EARN -> activeTab = StudioTab.EARN
            else -> onBack()
        }
    }

    if (showShopping && myProfile.monetizationActive) {
        ShoppingMarketplaceView(
            myUserId = myProfile.userId,
            productsState = productsState,
            onBack = { showShopping = false },
            onOpenSell = { showSellSheet = true },
            onBuyInquiry = onBuyInquiry,
            onShareProduct = onShareProduct,
            onDeleteProduct = onDeleteProduct
        )
        if (showSellSheet) {
            SellProductBottomSheet(
                onDismiss = { showSellSheet = false },
                onCreateProduct = onCreateProduct
            )
        }
        return
    }

    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else StudioInk
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else StudioMuted
    val divider = if (isDark) Color(0xFF262B31) else StudioBorder

    Column(modifier = Modifier.fillMaxSize().background(pageBg)) {
        // YouTube Studio clean top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(pageBg)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("earn_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Home", tint = onBg)
                }
                Column {
                    Text(
                        text = "Creator Studio",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = onBg
                    )
                    Text(
                        text = "Indian Instagram",
                        style = MaterialTheme.typography.labelSmall,
                        color = muted
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 10.dp)) {
                UserAvatar(
                    imageUrl = myProfile.avatarUrl,
                    displayName = myProfile.displayName,
                    size = 32.dp
                )
            }
        }
        HorizontalDivider(thickness = 0.8.dp, color = divider)

        // Studio tab content
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                StudioTab.DASHBOARD -> StudioDashboardTab(
                    myProfile = myProfile,
                    myPosts = myPosts,
                    myReels = myReels,
                    validViews90d = validViews90d,
                    onCreateContent = onOpenAddContent,
                    onOpenEarnTab = { activeTab = StudioTab.EARN }
                )
                StudioTab.CONTENT -> StudioContentTab(
                    myPosts = myPosts,
                    myReels = myReels,
                    onDeletePost = onDeletePost,
                    onDeleteReel = onDeleteReel,
                    onCreateContent = onOpenAddContent
                )
                StudioTab.ANALYTICS -> StudioAnalyticsTab(
                    myProfile = myProfile,
                    myPosts = myPosts,
                    myReels = myReels,
                    validViewRecords = validViewRecords,
                    lastUpdatedMs = lastUpdatedMs
                )
                StudioTab.COMMUNITY -> StudioCommunityTab(
                    notifications = notifications,
                    myProfile = myProfile
                )
                StudioTab.EARN -> StudioEligibilityTab(
                    myProfile = myProfile,
                    validViews90d = validViews90d,
                    lastUpdatedMs = lastUpdatedMs,
                    myApplication = myApplication,
                    productCount = (productsState as? UiState.Success)?.data?.size ?: 0,
                    isBusy = isBusy,
                    onApplyMonetization = onApplyMonetization,
                    onOpenAddContent = onOpenAddContent,
                    onOpenShopping = { showShopping = true },
                    onOpenSell = { showSellSheet = true },
                    onLockedFeature = { lockedFeatureTitle = it }
                )
            }
        }

        // YouTube Studio 5-tab bottom navigation bar
        HorizontalDivider(thickness = 0.8.dp, color = divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(pageBg)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(62.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudioTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val tint = if (selected) onBg else muted
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp)
                        .clickable { activeTab = tab }
                        .testTag(tab.tag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint = if (selected && tab == StudioTab.EARN) StudioBlue else tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = if (selected && tab == StudioTab.EARN) StudioBlue else tint,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    lockedFeatureTitle?.let { feature ->
        MonetizationLockedDialog(
            featureName = feature,
            followersCount = myProfile.followersCount,
            validViews90d = validViews90d,
            applicationStatus = myApplication?.status.orEmpty(),
            onDismiss = { lockedFeatureTitle = null }
        )
    }

    if (showSellSheet && myProfile.monetizationActive) {
        SellProductBottomSheet(
            onDismiss = { showSellSheet = false },
            onCreateProduct = onCreateProduct
        )
    }
}

@Composable
private fun StudioEligibilityTab(
    myProfile: UserProfile,
    validViews90d: Long,
    lastUpdatedMs: Long,
    myApplication: MonetizationApplication?,
    productCount: Int,
    isBusy: Boolean,
    onApplyMonetization: () -> Unit,
    onOpenAddContent: () -> Unit,
    onOpenShopping: () -> Unit,
    onOpenSell: () -> Unit,
    onLockedFeature: (String) -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else StudioInk
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else StudioMuted
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else Color.White
    val border = if (isDark) Color(0xFF2B3137) else StudioBorder

    val prefs = remember(context) { context.getSharedPreferences("studio_prefs", Context.MODE_PRIVATE) }
    val guidelinesKey = "guidelines_accepted_${myProfile.userId}"
    var guidelinesAccepted by remember(guidelinesKey) { mutableStateOf(prefs.getBoolean(guidelinesKey, false)) }
    var showGuidelinesDialog by remember { mutableStateOf(false) }
    var showTwoStepDialog by remember { mutableStateOf(false) }
    var emailVerifyNotice by remember { mutableStateOf<String?>(null) }

    val authUser = remember { runCatching { Firebase.auth.currentUser }.getOrNull() }
    val isEmailVerified = authUser?.isEmailVerified == true
    val isGoogleLinked = authUser?.providerData?.any { it.providerId == "google.com" } == true
    val hasMfaEnrolled = remember(authUser) {
        runCatching { authUser?.multiFactor?.enrolledFactors?.isNotEmpty() == true }.getOrDefault(false)
    }
    val twoStepCompleted = hasMfaEnrolled || (isGoogleLinked && isEmailVerified)

    val followers = myProfile.followersCount
    val monetizationActive = myProfile.monetizationActive
    val isEligible = followers >= MonetizationRepository.REQUIRED_FOLLOWERS_90D &&
        validViews90d >= MonetizationRepository.REQUIRED_VALID_VIEWS_90D
    val appStatus = myApplication?.status.orEmpty()

    // Real 90-day eligibility period & countdown from account creation date
    val nowMs = remember(lastUpdatedMs) { lastUpdatedMs.coerceAtLeast(System.currentTimeMillis()) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("en-IN")) }
    val timestampFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.forLanguageTag("en-IN")) }
    val accountCreatedMs = myProfile.createdAt?.toDate()?.time ?: nowMs
    val initialWindowEndMs = accountCreatedMs + MonetizationRepository.NINETY_DAYS_MS
    val dayMs = 24L * 60L * 60L * 1000L
    val daysRemaining = ((initialWindowEndMs - nowMs) / dayMs).coerceAtLeast(0L)
    val isRollingWindow = nowMs >= initialWindowEndMs
    val windowStartLabel = dateFmt.format(Date(if (isRollingWindow) nowMs - MonetizationRepository.NINETY_DAYS_MS else accountCreatedMs))
    val windowEndLabel = dateFmt.format(Date(if (isRollingWindow) nowMs else initialWindowEndMs))

    val applyAllowed = isEligible && !monetizationActive && appStatus != "pending" && !isBusy

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Eligibility Heading + Updated Timestamp
            item(key = "eligibility_heading") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Eligibility",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = onBg
                        )
                        EligibilityStatusPill(
                            monetizationActive = monetizationActive,
                            appStatus = appStatus,
                            isEligible = isEligible
                        )
                    }
                    Text(
                        text = "Showing data as of ${timestampFmt.format(Date(nowMs))}  •  Real-time Firebase sync",
                        style = MaterialTheme.typography.labelSmall,
                        color = muted
                    )
                }
            }

            // 2. Monetization Targets Section
            item(key = "targets_header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "How do I qualify?",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = onBg
                    )
                    Text(
                        text = "Reach both targets within 90 days to unlock Apply Now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted
                    )
                }
            }

            item(key = "target_followers") {
                EligibilityTargetCard(
                    title = "Followers",
                    subtitle = "Target: 1,000 real followers",
                    currentValue = followers,
                    targetValue = MonetizationRepository.REQUIRED_FOLLOWERS_90D,
                    unitLabel = "followers",
                    accentColor = StudioBlue
                )
            }

            item(key = "target_valid_views") {
                EligibilityTargetCard(
                    title = "Valid Views (Last 90 days)",
                    subtitle = "Target: 5,00,000 unique valid views",
                    currentValue = validViews90d,
                    targetValue = MonetizationRepository.REQUIRED_VALID_VIEWS_90D,
                    unitLabel = "views",
                    accentColor = StudioBlue
                )
            }

            // 3. 90-Day Eligibility Window & Countdown + Anti-Fake Notice
            item(key = "window_countdown") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else StudioSoftBg,
                    modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = StudioBlue, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "90-day eligibility window",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = onBg
                                )
                            }
                            Surface(shape = RoundedCornerShape(6.dp), color = StudioBlueTint) {
                                Text(
                                    text = if (isRollingWindow) "Rolling 90d" else "$daysRemaining days left",
                                    color = StudioBlue,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "Period: $windowStartLabel – $windowEndLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = muted
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Fake followers, self-views, and duplicate views are never counted.",
                                style = MaterialTheme.typography.labelSmall,
                                color = muted
                            )
                        }
                    }
                }
            }

            // 4. Next Steps Checklist
            item(key = "next_steps") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Next steps",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = onBg
                        )

                        NextStepRow(
                            stepNumber = 1,
                            title = "Account Verification",
                            description = if (isEmailVerified) {
                                "Your email address and creator profile are verified."
                            } else {
                                "Verify your account email to secure monetization eligibility."
                            },
                            statusLabel = if (isEmailVerified) "Done" else "Pending",
                            completed = isEmailVerified,
                            showLineBelow = true,
                            actionLabel = if (!isEmailVerified && authUser != null) "Send verification email" else null,
                            onAction = if (!isEmailVerified && authUser != null) {
                                {
                                    authUser.sendEmailVerification()
                                        .addOnSuccessListener { emailVerifyNotice = "Verification email sent! Please check your inbox." }
                                        .addOnFailureListener { emailVerifyNotice = "Could not send email right now. Please try again later." }
                                }
                            } else null
                        )

                        emailVerifyNotice?.let { note ->
                            Text(note, style = MaterialTheme.typography.labelSmall, color = StudioBlue)
                        }

                        NextStepRow(
                            stepNumber = 2,
                            title = "2-Step Verification",
                            description = if (twoStepCompleted) {
                                "Protected by verified Google account security."
                            } else {
                                "Protect your account with Google 2-Step Verification."
                            },
                            statusLabel = if (twoStepCompleted) "Protected" else "Review",
                            completed = twoStepCompleted,
                            showLineBelow = true,
                            actionLabel = "Manage in Google Security",
                            onAction = { showTwoStepDialog = true }
                        )

                        NextStepRow(
                            stepNumber = 3,
                            title = "Creator Guidelines",
                            description = if (guidelinesAccepted) {
                                "You accepted original content and anti-fake-view guidelines."
                            } else {
                                "Review and accept monetization safety & originality rules."
                            },
                            statusLabel = if (guidelinesAccepted) "Accepted" else "Required",
                            completed = guidelinesAccepted,
                            showLineBelow = true,
                            actionLabel = if (guidelinesAccepted) "View guidelines" else "Review & accept",
                            onAction = { showGuidelinesDialog = true }
                        )

                        NextStepRow(
                            stepNumber = 4,
                            title = "Monetization Application",
                            description = when {
                                monetizationActive -> "Approved by Admin. Your creator monetization is active."
                                appStatus == "pending" -> "Submitted and waiting for Admin review."
                                appStatus == "rejected" -> "Rejected: ${myApplication?.adminNote?.ifBlank { "Please review valid views guidelines." }}"
                                isEligible -> "Targets met! Tap Apply Now below to submit for Admin approval."
                                else -> "Unlocks after 1,000 Followers and 5,00,000 Valid Views (90d)."
                            },
                            statusLabel = when {
                                monetizationActive -> "Approved"
                                appStatus == "pending" -> "Pending"
                                appStatus == "rejected" -> "Rejected"
                                isEligible -> "Ready"
                                else -> "Locked"
                            },
                            completed = monetizationActive,
                            showLineBelow = false
                        )
                    }
                }
            }

            // 5. Apply Now + Application Status Card
            item(key = "apply_section") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth().border(1.dp, border, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when {
                            monetizationActive -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(22.dp))
                                    Text(
                                        text = "Application Approved — Monetization Active",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = StudioGreen
                                    )
                                }
                                Text(
                                    text = "Admin approved your creator account. Add, Shopping, Sell, and Share are now unlocked.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = muted
                                )
                            }
                            appStatus == "pending" -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = StudioAmber, modifier = Modifier.size(22.dp))
                                    Text(
                                        text = "Application Pending Admin Approval",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = StudioAmber
                                    )
                                }
                                Text(
                                    text = "We are reviewing your real followers and unique 90-day valid views. You will be notified once approved.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = muted
                                )
                            }
                            appStatus == "rejected" -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StudioRed, modifier = Modifier.size(22.dp))
                                    Text(
                                        text = "Application Rejected",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = StudioRed
                                    )
                                }
                                Text(
                                    text = myApplication?.adminNote?.ifBlank { "Please meet all creator guidelines and valid view requirements." }
                                        ?: "Please meet all creator guidelines and valid view requirements.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = muted
                                )
                            }
                        }

                        if (!monetizationActive && appStatus != "pending") {
                            Button(
                                onClick = onApplyMonetization,
                                enabled = applyAllowed,
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioBlue,
                                    disabledContainerColor = if (isDark) Color(0xFF2B3137) else Color(0xFFE5E7EB),
                                    disabledContentColor = muted
                                ),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("apply_monetization_button")
                            ) {
                                Text(
                                    text = if (appStatus == "rejected") "Re-Apply Now" else "Apply Now",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                            if (!isEligible) {
                                Text(
                                    text = "Apply Now unlocks automatically when both 1,000 Followers and 5,00,000 Valid Views (90 days) are reached.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = muted
                                )
                            }
                        }
                    }
                }
            }

            // 6. Monetization Benefits (Locked until Admin Approval)
            item(key = "benefits_header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = "Monetization benefits",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = onBg
                    )
                    Text(
                        text = if (monetizationActive) {
                            "Unlocked! Use all creator tools below."
                        } else {
                            "Unlocks after Admin approves your monetization application."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = muted
                    )
                }
            }

            item(key = "benefits_row1") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StudioBenefitCard(
                        title = "Add",
                        subtitle = "Create creator photos & videos",
                        icon = Icons.Rounded.AddCircleOutline,
                        accent = StudioBlue,
                        locked = !monetizationActive,
                        tag = "earn_tool_add",
                        modifier = Modifier.weight(1f),
                        onClick = { if (monetizationActive) onOpenAddContent() else onLockedFeature("Add") }
                    )
                    StudioBenefitCard(
                        title = "Shopping",
                        subtitle = "$productCount active products",
                        icon = Icons.Rounded.ShoppingBag,
                        accent = Color(0xFF7C3AED),
                        locked = !monetizationActive,
                        tag = "earn_tool_shopping",
                        modifier = Modifier.weight(1f),
                        onClick = { if (monetizationActive) onOpenShopping() else onLockedFeature("Shopping") }
                    )
                }
            }

            item(key = "benefits_row2") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StudioBenefitCard(
                        title = "Sell",
                        subtitle = "List & sell products",
                        icon = Icons.Rounded.Storefront,
                        accent = StudioGreen,
                        locked = !monetizationActive,
                        tag = "earn_tool_sell",
                        modifier = Modifier.weight(1f),
                        onClick = { if (monetizationActive) onOpenSell() else onLockedFeature("Sell") }
                    )
                    StudioBenefitCard(
                        title = "Share",
                        subtitle = "Share content & store",
                        icon = Icons.Rounded.Share,
                        accent = Color(0xFFDB2777),
                        locked = !monetizationActive,
                        tag = "earn_tool_share",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (monetizationActive) {
                                val shareText = "Check out ${myProfile.displayName} (@${myProfile.username})'s creator store & content on Indian Instagram!"
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching { context.startActivity(Intent.createChooser(intent, "Share Creator Content")) }
                            } else {
                                onLockedFeature("Share")
                            }
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showGuidelinesDialog) {
        CreatorGuidelinesDialog(
            alreadyAccepted = guidelinesAccepted,
            onAccept = {
                prefs.edit().putBoolean(guidelinesKey, true).apply()
                guidelinesAccepted = true
            },
            onDismiss = { showGuidelinesDialog = false }
        )
    }

    if (showTwoStepDialog) {
        TwoStepVerificationDialog(
            isProtected = twoStepCompleted,
            onDismiss = { showTwoStepDialog = false }
        )
    }
}
