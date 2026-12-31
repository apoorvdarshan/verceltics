package com.apoorvdarshan.verceltics.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.R
import com.apoorvdarshan.verceltics.ui.components.AppPullToRefresh
import com.apoorvdarshan.verceltics.ui.components.AppToolbarAction
import com.apoorvdarshan.verceltics.ui.components.ThemedModalBottomSheet
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ExternalLinkIcon
import com.apoorvdarshan.verceltics.ui.components.lines.FilledGroup
import com.apoorvdarshan.verceltics.ui.components.lines.GroupDivider
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.LinesPage
import com.apoorvdarshan.verceltics.ui.components.lines.LogoLines
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SegmentedChoice
import com.apoorvdarshan.verceltics.ui.components.lines.pageMargin
import com.apoorvdarshan.verceltics.ui.screens.about.AboutAppearance
import com.apoorvdarshan.verceltics.ui.screens.about.AboutDestination
import com.apoorvdarshan.verceltics.ui.screens.about.AboutScreenAction
import com.apoorvdarshan.verceltics.ui.screens.about.AboutScreenState
import com.apoorvdarshan.verceltics.ui.screens.about.AboutUpdateState
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.util.Locale

/** Stateless About surface. Root owns persistence, update work, and external Android intents. */
@Composable
fun AboutScreen(
    state: AboutScreenState,
    onAction: (AboutScreenAction) -> Unit,
    modifier: Modifier = Modifier,
    isSampleData: Boolean = false,
    onToggleSampleData: (() -> Unit)? = null,
    hasPro: Boolean? = null,
    onUnlockPro: () -> Unit = {},
    tipJarContent: (@Composable () -> Unit)? = null,
) {
    LinesPage(title = stringResource(R.string.about_title), modifier = modifier.testTag("about")) {
        // Pulling About re-checks Google Play for updates, the only live data on this screen. A tap
        // on the update row keeps showing only the row's own spinner.
        AppPullToRefresh(
            isRefreshing = state.update == AboutUpdateState.Checking,
            onRefresh = { onAction(AboutScreenAction.CheckForUpdates) },
            enabled = state.update != AboutUpdateState.NotConfigured,
            modifier = Modifier.fillMaxSize(),
            testTag = "about.refresh",
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("about.content"),
                contentPadding = PaddingValues(start = pageMargin(), top = 10.dp, end = pageMargin(), bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(SectionGap),
            ) {
                item(key = "updates") {
                    AboutSectionCard(
                        title = stringResource(R.string.about_section_app),
                        testTag = "about.section.app",
                    ) {
                        UpdateRow(
                            versionName = state.version.name,
                            state = state.update,
                            onCheck = { onAction(AboutScreenAction.CheckForUpdates) },
                            onInstall = { onAction(AboutScreenAction.InstallUpdate(it)) },
                        )
                    }
                }

                if (hasPro != null) {
                    item(key = "pro") {
                        AboutSectionCard(
                            title = stringResource(R.string.about_section_pro),
                            testTag = "about.section.pro",
                        ) {
                            if (hasPro) {
                                AboutActionRow(
                                    icon = Icons.Rounded.Verified,
                                    title = stringResource(R.string.about_pro_active),
                                    subtitle = stringResource(R.string.about_pro_active_subtitle),
                                    testTag = "about.pro.active",
                                    iconTint = Lines.colors.lineHosting,
                                )
                            } else {
                                AboutActionRow(
                                    icon = Icons.Rounded.Verified,
                                    title = stringResource(R.string.about_pro_unlock),
                                    subtitle = stringResource(R.string.about_pro_unlock_subtitle),
                                    testTag = "about.pro.unlock",
                                    iconTint = Lines.colors.lineHosting,
                                    onClick = onUnlockPro,
                                )
                            }
                            AboutDivider()
                            DestinationRow(
                                icon = Icons.Rounded.CreditCard,
                                title = stringResource(R.string.about_manage_subscription),
                                subtitle = stringResource(R.string.about_manage_subscription_subtitle),
                                destination = AboutDestination.MANAGE_SUBSCRIPTION,
                                onAction = onAction,
                            )
                        }
                    }
                }

                if (onToggleSampleData != null) {
                    item(key = "sample-data") {
                        AboutSectionCard(title = "Preview", testTag = "about.section.sample") {
                            AboutActionRow(
                                icon = Icons.Rounded.Language,
                                title = if (isSampleData) "Exit sample data" else "Show sample data",
                                subtitle = if (isSampleData) {
                                    "Go back to your own accounts."
                                } else {
                                    "Try example hosting, domains and sites. Your accounts stay separate."
                                },
                                testTag = "about.sampleData",
                                onClick = onToggleSampleData,
                            )
                        }
                    }
                }

                item(key = "appearance") {
                    AppearanceSection(
                        selected = state.appearance,
                        onSelected = { onAction(AboutScreenAction.SelectAppearance(it)) },
                    )
                }

                item(key = "links") {
                    AboutSectionCard(
                        title = stringResource(R.string.about_section_links),
                        testTag = "about.section.links",
                    ) {
                        DestinationRow(
                            icon = Icons.Rounded.Language,
                            title = stringResource(R.string.about_website),
                            subtitle = stringResource(R.string.about_website_subtitle),
                            destination = AboutDestination.WEBSITE,
                            onAction = onAction,
                        )
                        AboutDivider()
                        DestinationRow(
                            icon = Icons.Rounded.Code,
                            title = stringResource(R.string.about_source_code),
                            subtitle = stringResource(R.string.about_source_code_subtitle),
                            destination = AboutDestination.SOURCE_CODE,
                            onAction = onAction,
                        )
                        AboutDivider()
                        DestinationRow(
                            icon = Icons.Rounded.Business,
                            title = stringResource(R.string.about_linkedin),
                            subtitle = stringResource(R.string.about_linkedin_subtitle),
                            destination = AboutDestination.LINKED_IN,
                            onAction = onAction,
                        )
                        AboutDivider()
                        DestinationRow(
                            icon = Icons.Rounded.AlternateEmail,
                            title = stringResource(R.string.about_x),
                            subtitle = stringResource(R.string.about_x_subtitle),
                            destination = AboutDestination.X_PROFILE,
                            onAction = onAction,
                        )
                        AboutDivider()
                        DestinationRow(
                            icon = Icons.Rounded.PhotoCamera,
                            title = stringResource(R.string.about_instagram),
                            subtitle = stringResource(R.string.about_instagram_subtitle),
                            destination = AboutDestination.INSTAGRAM_PROFILE,
                            onAction = onAction,
                        )
                        AboutDivider()
                        DestinationRow(
                            icon = Icons.Rounded.ChatBubbleOutline,
                            title = stringResource(R.string.about_discord),
                            subtitle = stringResource(R.string.about_discord_subtitle),
                            destination = AboutDestination.DISCORD,
                            onAction = onAction,
                        )
                    }
                }

                item(key = "support") {
                    AboutSectionCard(
                        title = stringResource(R.string.about_section_support),
                        testTag = "about.section.support",
                    ) {
                        AboutActionRow(
                            icon = Icons.Rounded.RateReview,
                            title = stringResource(R.string.about_rate_app),
                            subtitle = stringResource(R.string.about_rate_app_subtitle),
                            testTag = "about.action.rate",
                            onClick = { onAction(AboutScreenAction.RateApp) },
                        )
                        AboutDivider()
                        AboutActionRow(
                            icon = Icons.Rounded.Share,
                            title = stringResource(R.string.about_share),
                            subtitle = stringResource(R.string.about_share_subtitle),
                            testTag = "about.action.share",
                            onClick = { onAction(AboutScreenAction.ShareApp) },
                        )
                        AboutDivider()
                        DestinationRow(
                            icon = Icons.Rounded.Star,
                            title = stringResource(R.string.about_star_github),
                            subtitle = stringResource(R.string.about_star_github_subtitle),
                            destination = AboutDestination.SOURCE_CODE,
                            onAction = onAction,
                        )
                        AboutDivider()
                        DestinationRow(
                            icon = Icons.Rounded.ThumbUp,
                            title = stringResource(R.string.about_product_hunt),
                            subtitle = stringResource(R.string.about_product_hunt_subtitle),
                            destination = AboutDestination.PRODUCT_HUNT,
                            onAction = onAction,
                        )
                    }
                }

                if (tipJarContent != null) {
                    item(key = "developer-support") {
                        AboutSectionCard(
                            title = stringResource(R.string.about_section_developer_support),
                            testTag = "about.section.developerSupport",
                        ) {
                            tipJarContent()
                        }
                    }
                }

                item(key = "help") {
                    AboutSectionCard(
                        title = stringResource(R.string.about_section_help),
                        testTag = "about.section.help",
                    ) {
                        DestinationRow(
                            icon = Icons.Rounded.Email,
                            title = stringResource(R.string.about_contact),
                            subtitle = stringResource(R.string.about_contact_subtitle),
                            destination = AboutDestination.CONTACT,
                            onAction = onAction,
                        )
                        AboutDivider()
                        FeedbackRow(
                            icon = Icons.Rounded.BugReport,
                            title = stringResource(R.string.about_report_issue),
                            githubSubtitle = stringResource(R.string.about_report_github_subtitle),
                            discordHint = stringResource(R.string.about_report_discord_hint),
                            githubDestination = AboutDestination.REPORT_ISSUE,
                            discordDestination = AboutDestination.DISCORD_BUG_REPORT,
                            testTag = "about.feedback.bug",
                            onAction = onAction,
                        )
                        AboutDivider()
                        FeedbackRow(
                            icon = Icons.Rounded.Lightbulb,
                            title = stringResource(R.string.about_request_feature),
                            githubSubtitle = stringResource(R.string.about_request_github_subtitle),
                            discordHint = stringResource(R.string.about_request_discord_hint),
                            githubDestination = AboutDestination.REQUEST_FEATURE,
                            discordDestination = AboutDestination.DISCORD_FEATURE_REQUEST,
                            testTag = "about.feedback.feature",
                            onAction = onAction,
                        )
                    }
                }

                item(key = "legal") {
                    AboutSectionCard(
                        title = stringResource(R.string.about_section_legal),
                        testTag = "about.section.legal",
                    ) {
                        DestinationRow(
                            icon = Icons.Rounded.PrivacyTip,
                            title = stringResource(R.string.about_privacy),
                            subtitle = stringResource(R.string.about_privacy_subtitle),
                            destination = AboutDestination.PRIVACY_POLICY,
                            onAction = onAction,
                        )
                        AboutDivider()
                        DestinationRow(
                            icon = Icons.Rounded.Description,
                            title = stringResource(R.string.about_terms),
                            subtitle = stringResource(R.string.about_terms_subtitle),
                            destination = AboutDestination.TERMS_OF_SERVICE,
                            onAction = onAction,
                        )
                        AboutDivider()
                        DestinationRow(
                            icon = Icons.Rounded.Verified,
                            title = stringResource(R.string.about_license),
                            subtitle = stringResource(R.string.about_license_subtitle),
                            destination = AboutDestination.LICENSE,
                            onAction = onAction,
                        )
                    }
                }

                item(key = "footer") { AboutFooter() }
            }
        }
    }
}

/** About rows stay readable on tablets and wide windows, like the iOS 960pt regular-width cap. */
internal val AboutContentMaxWidth = 720.dp

@Composable
private fun AppearanceSection(
    selected: AboutAppearance,
    onSelected: (AboutAppearance) -> Unit,
) {
    AboutSectionCard(
        title = stringResource(R.string.about_section_appearance),
        testTag = "about.section.appearance",
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SegmentedChoice(
                    choices = AboutAppearance.entries.map {
                        Choice(it, appearanceTitle(it), testTag = "about.appearance.${it.persistedValue}")
                    },
                    selected = selected,
                    onSelected = onSelected,
                    trackColor = Lines.colors.surfaceRaised,
                    role = Role.RadioButton,
                    stacked = LocalDensity.current.fontScale >= 1.5f || this@BoxWithConstraints.maxWidth < 240.dp,
                )
                Text(
                    appearanceExplanation(selected),
                    modifier = Modifier.padding(horizontal = 4.dp),
                    style = Lines.type.supporting,
                    color = Lines.colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun UpdateRow(
    versionName: String,
    state: AboutUpdateState,
    onCheck: () -> Unit,
    onInstall: (String) -> Unit,
) {
    when (state) {
        AboutUpdateState.NotConfigured -> AboutActionRow(
            icon = Icons.Rounded.Verified,
            title = stringResource(R.string.about_check_updates),
            subtitle = stringResource(R.string.about_updates_not_configured, versionName),
            testTag = "about.update.notConfigured",
        )

        AboutUpdateState.Idle -> AboutActionRow(
            icon = Icons.Rounded.Sync,
            title = stringResource(R.string.about_check_updates),
            subtitle = stringResource(R.string.about_version_format, versionName),
            testTag = "about.update.check",
            onClick = onCheck,
        )

        AboutUpdateState.Checking -> AboutActionRow(
            icon = Icons.Rounded.Sync,
            title = stringResource(R.string.about_checking_updates),
            subtitle = stringResource(R.string.about_version_format, versionName),
            testTag = "about.update.checking",
            isBusy = true,
        )

        is AboutUpdateState.Current -> AboutActionRow(
            icon = Icons.Rounded.Verified,
            title = stringResource(R.string.about_check_updates),
            subtitle = stringResource(R.string.about_version_current, state.checkedVersion),
            testTag = "about.update.current",
            onClick = onCheck,
        )

        is AboutUpdateState.Available -> AboutActionRow(
            icon = Icons.Rounded.SystemUpdate,
            title = stringResource(R.string.about_update_available),
            subtitle = if (state.latestVersion.isBlank()) {
                stringResource(R.string.about_update_ready_generic)
            } else {
                stringResource(R.string.about_version_ready, state.latestVersion)
            },
            testTag = "about.update.available",
            iconTint = Lines.colors.success,
            onClick = { onInstall(state.destinationUri) },
        )

        is AboutUpdateState.Failed -> AboutActionRow(
            icon = Icons.Rounded.Warning,
            title = stringResource(R.string.about_update_failed),
            subtitle = stringResource(R.string.about_update_failed_detail, state.message),
            testTag = "about.update.failed",
            iconTint = Lines.colors.warning,
            onClick = onCheck,
        )
    }
}

@Composable
private fun AboutSectionCard(
    title: String,
    testTag: String,
    content: @Composable () -> Unit,
) {
    Column(Modifier.widthIn(max = AboutContentMaxWidth).fillMaxWidth().testTag(testTag)) {
        SectionTitle(title)
        FilledGroup { content() }
    }
}

@Composable
private fun FeedbackRow(
    icon: ImageVector,
    title: String,
    githubSubtitle: String,
    discordHint: String,
    githubDestination: AboutDestination,
    discordDestination: AboutDestination,
    testTag: String,
    onAction: (AboutScreenAction) -> Unit,
) {
    var showChoices by rememberSaveable { mutableStateOf(false) }
    AboutActionRow(
        icon = icon,
        title = title,
        subtitle = stringResource(R.string.about_feedback_subtitle),
        testTag = testTag,
        onClick = { showChoices = true },
    )

    if (showChoices) {
        ThemedModalBottomSheet(onDismissRequest = { showChoices = false }, testTag = "$testTag.dialog") {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = Rail.PageMargin, end = Rail.PageMargin, bottom = 24.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        modifier = Modifier.weight(1f).semantics { heading() },
                        style = Lines.type.title,
                        color = Lines.colors.textPrimary,
                    )
                    AppToolbarAction(onClick = { showChoices = false }, testTag = "$testTag.close") {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.about_feedback_close),
                            modifier = Modifier.size(24.dp),
                            tint = Lines.colors.textSecondary,
                        )
                    }
                }
                Text(
                    stringResource(R.string.about_feedback_intro),
                    modifier = Modifier.padding(bottom = 18.dp),
                    style = Lines.type.body,
                    color = Lines.colors.textSecondary,
                )
                FilledGroup {
                    GroupRow(
                        title = stringResource(R.string.about_feedback_github),
                        subtitle = githubSubtitle,
                        icon = Icons.Rounded.Code,
                        testTag = "$testTag.github",
                        trailing = { ExternalLinkIcon() },
                        onClick = {
                            showChoices = false
                            onAction(AboutScreenAction.OpenDestination(githubDestination))
                        },
                    )
                    GroupDivider(hasIcon = true)
                    GroupRow(
                        title = stringResource(R.string.about_feedback_discord),
                        subtitle = discordHint,
                        icon = Icons.Rounded.ChatBubbleOutline,
                        testTag = "$testTag.discord",
                        trailing = { ExternalLinkIcon() },
                        onClick = {
                            showChoices = false
                            onAction(AboutScreenAction.OpenDestination(discordDestination))
                        },
                    )
                }
                Text(
                    stringResource(R.string.about_feedback_public),
                    modifier = Modifier.padding(start = 4.dp, top = 14.dp),
                    style = Lines.type.supporting,
                    color = Lines.colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun DestinationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    destination: AboutDestination,
    onAction: (AboutScreenAction) -> Unit,
) {
    AboutActionRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        testTag = "about.destination.${destination.name.lowercase(Locale.ROOT)}",
        onClick = { onAction(AboutScreenAction.OpenDestination(destination)) },
    )
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    iconTint: Color = Lines.colors.textSecondary,
    isBusy: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    GroupRow(
        title = title,
        subtitle = subtitle,
        leading = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = iconTint) },
        showsChevron = onClick != null && !isBusy,
        testTag = testTag,
        trailing = if (isBusy) {
            {
                LineProgress(
                    modifier = Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
                    color = Lines.colors.textSecondary,
                )
            }
        } else {
            null
        },
        onClick = onClick.takeUnless { isBusy },
    )
}

@Composable
private fun AboutDivider() = GroupDivider(hasIcon = true)

@Composable
private fun AboutFooter() {
    Column(
        Modifier
            .widthIn(max = AboutContentMaxWidth)
            .fillMaxWidth()
            .testTag("about.footer"),
    ) {
        LogoLines(Modifier.width(60.dp))
        Text(
            stringResource(R.string.about_made_by),
            modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
            style = Lines.type.supporting.copy(fontWeight = FontWeight.SemiBold),
            color = Lines.colors.textPrimary,
        )
        Text(
            stringResource(R.string.about_disclaimer),
            style = Lines.type.supporting,
            color = Lines.colors.textTertiary,
        )
    }
}

@Composable
private fun appearanceTitle(appearance: AboutAppearance): String = when (appearance) {
    AboutAppearance.SYSTEM -> stringResource(R.string.about_appearance_system)
    AboutAppearance.LIGHT -> stringResource(R.string.about_appearance_light)
    AboutAppearance.DARK -> stringResource(R.string.about_appearance_dark)
}

@Composable
private fun appearanceExplanation(appearance: AboutAppearance): String = when (appearance) {
    AboutAppearance.SYSTEM -> stringResource(R.string.about_appearance_system_explanation)
    AboutAppearance.LIGHT -> stringResource(R.string.about_appearance_light_explanation)
    AboutAppearance.DARK -> stringResource(R.string.about_appearance_dark_explanation)
}
