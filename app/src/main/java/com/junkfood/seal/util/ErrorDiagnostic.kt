package com.junkfood.seal.util

import androidx.annotation.StringRes
import com.junkfood.seal.R

enum class DiagnosticAction {
    NONE,
    UPDATE_YTDLP,
    OPEN_COOKIES,
    OPEN_STORAGE_PERMISSION,
    OPEN_DIRECTORY_SETTINGS,
    OPEN_NETWORK_SETTINGS,
    OPEN_TROUBLESHOOTING,
}

data class ErrorDiagnosis(
    @StringRes val titleRes: Int,
    @StringRes val suggestionRes: Int,
    val action: DiagnosticAction = DiagnosticAction.NONE,
    @StringRes val actionLabelRes: Int? = null,
)

object ErrorDiagnostic {
    fun diagnose(throwable: Throwable?): ErrorDiagnosis? {
        val raw =
            buildString {
                    throwable?.message?.let { append(it).append('\n') }
                    throwable?.cause?.message?.let { append(it) }
                }
                .trim()
        if (raw.isEmpty()) return null
        val lower = raw.lowercase()

        return when {
            lower.contains("image_post_unsupported") ->
                ErrorDiagnosis(
                    titleRes = R.string.diag_image_post_title,
                    suggestionRes = R.string.diag_image_post_desc,
                )

            lower.contains("xhs_token_invalid") || lower.contains("xhs_sec_server") ->
                ErrorDiagnosis(
                    titleRes = R.string.diag_xhs_token_title,
                    suggestionRes = R.string.diag_xhs_token_desc,
                )

            lower.contains("no space left") ||
                lower.contains("enospc") ||
                lower.contains("low_storage") ||
                lower.contains("not enough space") ||
                lower.contains("insufficient storage") ->
                ErrorDiagnosis(
                    titleRes = R.string.diag_low_storage_title,
                    suggestionRes = R.string.diag_low_storage_desc,
                    action = DiagnosticAction.OPEN_DIRECTORY_SETTINGS,
                    actionLabelRes = R.string.diag_action_open_directory,
                )

            lower.contains("permission denied") ||
                lower.contains("eacces") ||
                lower.contains("operation not permitted") ->
                ErrorDiagnosis(
                    titleRes = R.string.diag_permission_title,
                    suggestionRes = R.string.diag_permission_desc,
                    action = DiagnosticAction.OPEN_STORAGE_PERMISSION,
                    actionLabelRes = R.string.diag_action_grant_storage,
                )

            lower.contains("javascript runtime") ||
                lower.contains("js runtime") ||
                lower.contains("n challenge") ||
                lower.contains("challenge solver") ->
                ErrorDiagnosis(
                    titleRes = R.string.diag_js_runtime_title,
                    suggestionRes = R.string.diag_js_runtime_desc,
                    action = DiagnosticAction.OPEN_TROUBLESHOOTING,
                    actionLabelRes = R.string.diag_action_open_troubleshooting,
                )

            lower.contains("fresh cookies") ||
                lower.contains("cookies are needed") ||
                lower.contains("ttwid") ||
                lower.contains("captcha") ||
                raw.contains("人机验证") ||
                lower.contains("sign in to confirm") ||
                lower.contains("not a bot") ||
                lower.contains("use --cookies") ||
                lower.contains("cookies-from-browser") ||
                lower.contains("login required") ||
                lower.contains("age-restricted") ||
                lower.contains("sign in to view") ||
                lower.contains("members-only") ||
                lower.contains("http error 401") ->
                ErrorDiagnosis(
                    titleRes = R.string.diag_cookie_title,
                    suggestionRes = R.string.diag_cookie_desc,
                    action = DiagnosticAction.OPEN_COOKIES,
                    actionLabelRes = R.string.diag_action_open_cookies,
                )

            lower.contains("http error 403") ||
                lower.contains("403: forbidden") ||
                lower.contains("unable to extract") ||
                lower.contains("nsig extraction failed") ||
                lower.contains("signature extraction failed") ||
                lower.contains("http error 412") ->
                ErrorDiagnosis(
                    titleRes = R.string.diag_ytdlp_outdated_title,
                    suggestionRes = R.string.diag_ytdlp_outdated_desc,
                    action = DiagnosticAction.UPDATE_YTDLP,
                    actionLabelRes = R.string.diag_action_update_ytdlp,
                )

            lower.contains("cellular") ||
                lower.contains("timed out") ||
                lower.contains("timeout") ||
                lower.contains("unable to resolve") ||
                lower.contains("getaddrinfo") ||
                lower.contains("connection reset") ||
                lower.contains("connection refused") ||
                lower.contains("proxyerror") ||
                lower.contains("network is unreachable") ||
                lower.contains("ssl:") ||
                lower.contains("eof occurred") ->
                ErrorDiagnosis(
                    titleRes = R.string.diag_network_title,
                    suggestionRes = R.string.diag_network_desc,
                    action = DiagnosticAction.OPEN_NETWORK_SETTINGS,
                    actionLabelRes = R.string.diag_action_open_network,
                )

            lower.contains("private video") ||
                lower.contains("video unavailable") ||
                lower.contains("has been removed") ||
                lower.contains("account associated with this video") ||
                lower.contains("http error 404") ||
                lower.contains("http error 410") ->
                ErrorDiagnosis(
                    titleRes = R.string.diag_unavailable_title,
                    suggestionRes = R.string.diag_unavailable_desc,
                )

            lower.contains("unsupported url") &&
                (lower.contains("weixin.qq.com/sph") ||
                    lower.contains("channels.weixin.qq.com")) ->
                ErrorDiagnosis(
                    titleRes = R.string.diag_wechat_sph_title,
                    suggestionRes = R.string.diag_wechat_sph_desc,
                )

            lower.contains("unsupported url") ->
                ErrorDiagnosis(
                    titleRes = R.string.diag_unsupported_url_title,
                    suggestionRes = R.string.diag_unsupported_url_desc,
                )

            else -> null
        }
    }
}
