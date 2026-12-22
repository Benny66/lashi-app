package com.poopjournal.domain

/**
 * 固定文案（附录 B.8 逐字）+ 本期实现补充文案。
 *
 * 与 `app/src/main/res/values/strings.xml` 双写，由 `CopyComplianceTest` 断言逐字一致；
 * 扫描违禁词时白名单句（免责声明整句、异常颜色中性提示整句、`Feeling.SATISFIED` 选项标签）整句豁免。
 */
object Copy {

    // ---- 附录 B.8 固定文案（逐字） ----
    const val HOME_EMPTY: String = "拉完记一笔，只要 3 下"
    const val GUIDE_SHAPE: String = "今天是什么形状？"
    const val GUIDE_COLOR: String = "什么颜色？"
    const val GUIDE_EASE: String = "拉得顺不顺？"
    const val GUIDE_FEELING: String = "拉完什么感觉？（可后补）"
    const val PLACEHOLDER_UNSELECTED: String = "点一下气泡，它会变样"
    const val SAVE_IDLE: String = "拉完了"
    const val SAVE_INCOMPLETE_PREFIX: String = "拉完了 · 还差 "
    const val SAVE_SAVING: String = "保存中…"
    const val SAVE_SUCCESS: String = "记下了"
    const val DRAFT_PROMPT: String = "上次的没记完，继续？"
    const val DRAFT_CONTINUE: String = "继续"
    const val DRAFT_DISCARD: String = "丢弃"
    const val DUPLICATE_PROMPT: String = "刚刚记过一笔，还要再记一条吗？"
    const val DUPLICATE_ANOTHER: String = "再记一笔"
    const val DUPLICATE_EDIT_LAST: String = "改上一条"
    const val DUPLICATE_CANCEL: String = "取消"
    const val COLOR_NOTICE: String = "这个颜色建议留意。偶尔一次可能和饮食有关；若持续出现，建议咨询医生。"
    const val LONG_SIT_HINT: String = "蹲了 10 分钟以上，起来活动一下更好。"
    const val DISCLAIMER: String = "本应用仅用于个人记录，不提供诊断或治疗建议。身体不适请及时就医。"
    const val STATS_EMPTY: String = "还没有足够的数据"
    const val SAMPLE_TOO_SMALL: String = "样本较少，仅作参考"

    // ---- 本期实现补充（中性、无判定词） ----
    const val TODAY_NOT_RECORDED: String = "今天还没记"
    const val MISSING_PREFIX: String = "还差："
    const val TIME_AFTER_NOW: String = "不能晚于现在"
    const val NOTE_TOO_LONG: String = "最多 200 字"
    const val SCENE_CUSTOM_HINT: String = "写个地方名，最多 10 个字"
    const val EXPORT_INCOMPLETE: String = "导出未完成"
    const val MOTION_REDUCED_HINT: String = "已简化动画，可在设置中切换列表模式"
    const val UNRECORDED_SCENE: String = "未记录场景"
    const val DATA_UNREADABLE: String = "数据无法读取"

    // ---- 便后感受台词（附录 B.4，设计统一口径，无医疗词） ----
    const val LINE_RELIEVED: String = "爽～"
    const val LINE_SATISFIED: String = "轻松了"
    const val LINE_NEUTRAL: String = "没事发生"
    const val LINE_INCOMPLETE: String = "还没完…"
    const val LINE_UNWELL: String = "不太舒服"

    const val APP_NAME: String = "便便日记"


    // ---- 批次 3：页面 / 无障碍 / 合规补充文案（中性、无判定词） ----
    const val KEY_MISSING_REQUIRED: String = "missing_prefix"
    const val SAVE_FAILED: String = "没记上，再试一次"
    const val STORAGE_FULL: String = "空间不足，清理后可重试"
    const val TODAY: String = "今天"
    const val YESTERDAY: String = "昨天"
    const val SUPPLEMENT_FEELING: String = "补感受"
    const val SUPPLEMENT_NOTE: String = "补备注"
    const val SAMPLE_BADGE: String = "示例"
    const val SAMPLE_DELETE: String = "删除示例"
    const val SHARE: String = "分享"
    const val UNDO: String = "撤销"
    const val DELETE: String = "删除"
    const val PURGE: String = "彻底删除"
    const val RESTORE: String = "恢复"
    const val CONFIRM: String = "确定"
    const val CLOSE: String = "关闭"
    const val CANCEL: String = "取消"
    const val RECORD_ENTRY: String = "记一笔"
    const val SCREEN_TIMELINE_CALENDAR: String = "日历"
    const val SCREEN_TRASH: String = "回收站"
    const val SCREEN_STATS: String = "统计"
    const val SCREEN_PROFILE: String = "我的"
    const val SCREEN_SETTINGS: String = "设置"
    const val SCREEN_ABOUT: String = "关于"
    const val SCREEN_POLICY: String = "隐私政策"
    const val SCREEN_PRIVACY: String = "隐私"
    const val SCREEN_DATA: String = "数据"
    const val SCREEN_PREFERENCES: String = "隐私与数据"
    const val STATS_OVERVIEW: String = "概览"
    const val STATS_SHAPE: String = "形状分布"
    const val STATS_SCENE_EASE: String = "场景 × 顺畅度"
    const val STATS_FEELING: String = "便后感受"
    const val RANGE_7D: String = "近 7 天"
    const val RANGE_30D: String = "近 30 天"
    const val STATS_TODAY_COUNT: String = "今日次数"
    const val STATS_WEEK_COUNT: String = "本周次数"
    const val STATS_SINCE_LAST: String = "距上次"
    const val STATS_STREAK: String = "连续记录天数"
    const val STATS_STREAK_SUFFIX: String = "天"
    const val CONSENT_SUMMARY: String = "本应用只在本机记录你的排便情况，用于个人回顾；数据不上传、不共享，也不提供医疗建议。"
    const val CONSENT_CHECK_POLICY: String = "我已阅读并同意《隐私政策》，同意本机处理我的排便健康数据"
    const val CONSENT_CHECK_AGE: String = "我已年满 14 周岁"
    const val CONSENT_AGREE: String = "同意并开始"
    const val CONSENT_DECLINE: String = "拒绝"
    const val CONSENT_VIEW_POLICY: String = "查看隐私政策"
    const val POLICY_TEXT: String = "《便便日记》隐私政策（摘要）\n\n一、处理目的：仅用于你本人的记录与回顾。\n二、处理方式：全部在你本机完成，应用不设账号、不做云同步。\n三、数据种类：记录内容（形状、颜色、异常特征、顺畅度、时长、便后感受、姿势、脚凳、场景、备注）、草稿与设置。\n四、加密与留存：本机数据库加密保存；删除后进入回收站，保留 7 天；导出文件由你自行选择保存位置。\n五、你的权利：可随时查看、修改、删除、导出；可在「我的 · 隐私与数据」撤回同意，撤回后立即清空本机数据并停止处理。\n六、匿名统计：默认关闭，开启需单独确认；只上报事件名与白名单属性，不含任何记录内容；可随时关闭并重置随机设备标识。\n七、联系方式：请通过应用商店页面反馈。"
    const val REVOKE_TITLE: String = "撤回同意并清空本机数据？"
    const val REVOKE_BODY: String = "撤回后将清空本机全部记录、草稿、回收站与缓存，并停止一切处理，无法恢复。"
    const val CLEAR_ALL: String = "清空全部记录"
    const val CLEAR_TITLE: String = "清空全部记录？"
    const val CLEAR_BODY: String = "回收站也会清空，无法恢复。"
    const val CLEAR_CHECK: String = "我已知晓并确认清空"
    const val SETTINGS_RECORD_MODE: String = "记录方式"
    const val MODE_VISUAL: String = "可视化"
    const val MODE_LIST: String = "简洁列表"
    const val SETTINGS_REDUCE_MOTION: String = "减弱动态效果"
    const val SETTINGS_VIBRATE: String = "轻震动反馈"
    const val SETTINGS_STATS: String = "匿名统计"
    const val STATS_CONFIRM_TITLE: String = "开启匿名统计？"
    const val STATS_CONFIRM_BODY: String = "只上报事件名与白名单属性，不含任何记录内容；可随时关闭，关闭即停止并重置随机设备标识。"
    const val STATS_CONFIRM_OK: String = "确认开启"
    const val SHARE_CARD_TITLE: String = "分享竖图"
    const val SHARE_CARD_NOTE: String = "显示备注"
    const val SHARE_CARD_SCENE_CUSTOM: String = "显示自定义场景名"
    const val SHARE_CARD_GENERATE: String = "生成预览"
    const val SHARE_CARD_HINT: String = "默认不显示备注与自定义场景名，时刻显示为上午 / 下午。"
    const val SHARE_PREVIEW_TITLE: String = "分享预览"
    const val SHARE_SAVE_IMAGE: String = "保存图片"
    const val SHARE_GO_SHARE: String = "去分享"
    const val SHARE_SAVED: String = "已保存到相册"
    const val SHARE_SAVED_AS: String = "已保存到你选的位置"
    const val SHARE_SAVE_FAILED: String = "保存失败，请重试"
    const val IP_EMPTY_TIMELINE_BODY: String = "噗噗在等你记下今天这一笔～"
    const val IP_EMPTY_STATS_BODY: String = "记几笔之后，噗噗就能帮你画出小图表啦"
    const val IP_EMPTY_TRASH_BODY: String = "回收站空空的，噗噗睡得很香"
    const val EXPORT_TITLE: String = "导出数据"
    const val EXPORT_JSON: String = "导出 JSON"
    const val EXPORT_CSV: String = "导出 CSV"
    const val DELETE_TITLE: String = "彻底删除这条记录？"
    const val DELETE_BODY: String = "彻底删除后无法恢复。"
    const val RESTORE_TITLE: String = "恢复这条记录？"
    const val OPTIONAL_TITLE: String = "其他选填"
    const val OPTIONAL_CONFIRM: String = "确认"
    const val FIELD_POSTURE: String = "姿势"
    const val FIELD_STOOL: String = "脚凳"
    const val FIELD_SCENE: String = "场景"
    const val FIELD_MARKERS: String = "异常特征"
    const val FIELD_DURATION: String = "时长"
    const val FIELD_NOTE: String = "备注"
    const val FIELD_OCCURRED_AT: String = "发生时间"
    const val TIME_EARLIER_TODAY: String = "今天更早"
    const val TIME_YESTERDAY: String = "昨天"
    const val TIME_PICK: String = "自选时间"
    const val ADD_SHORTCUT: String = "添加桌面快捷方式"
    const val SHORTCUT_SHORT: String = "记一笔"
    const val SHORTCUT_LONG: String = "便便日记 · 记一笔"
    const val SHORTCUT_DISABLED: String = "当前不可用"
    const val ABOUT_VERSION: String = "版本"
    const val ABOUT_CONTACT: String = "联系方式"
    const val ABOUT_CONTACT_VALUE: String = "请通过应用商店页面反馈"
    const val STATUS_SAVED: String = "已保存"
    const val SAMPLE_HINT: String = "这是一条示例，删除后不影响你的数据"
    const val LIST_MODE_SECTION_OPTIONAL: String = "其他选填（姿势 / 脚凳 / 场景 / 异常特征 / 时长 / 备注）"
    const val A11Y_SELECTED: String = "已选中"
    const val A11Y_NOT_SELECTED: String = "未选中"
    const val DATA_UNREADABLE_TITLE: String = "数据无法读取"
    const val DATA_UNREADABLE_CLEAR: String = "清空并重新开始"
    const val DATA_UNREADABLE_KEEP: String = "保留"

    // ---- 重设计新增（design.md D9，中性、无判定词） ----
    const val SCREEN_TIMELINE: String = "时间线"
    const val BACK: String = "返回"
    const val PREV_MONTH: String = "上个月"
    const val NEXT_MONTH: String = "下个月"
    const val TIME_HOUR: String = "时"
    const val TIME_MINUTE: String = "分"
    const val DELETED_ONE: String = "已删除这条记录"
    const val TRASH_EMPTY: String = "回收站是空的"
    const val CONSENT_POINT_LOCAL: String = "只存在这台手机里"
    const val CONSENT_POINT_OFFLINE: String = "不联网、不上传、不共享"
    const val CONSENT_POINT_EXPORT: String = "随时可导出、可删除"

    // ---- 文案键（供状态 / 规格里引用，页面按 key 取值，不自行拼串） ----
    const val KEY_STATS_EMPTY: String = "stats_empty"
    const val KEY_TODAY_NOT_RECORDED: String = "today_not_recorded"
    const val KEY_SAMPLE_TOO_SMALL: String = "sample_too_small"
    const val KEY_COLOR_NOTICE: String = "color_notice"
    const val KEY_SAVE_SUCCESS: String = "save_success"
    const val KEY_EXPORT_INCOMPLETE: String = "export_incomplete"

    /** 「已填 N 条」标注（统计口径统一由 `Stats` 返回，页面不自行计算）。 */
    fun filledCount(filled: Int): String = "已填 $filled 条"

    /** 保存键文案：未满时按「颜色、顺畅度」顺序拼接缺项标签。 */
    fun saveIncomplete(missingLabels: List<String>): String =
        if (missingLabels.isEmpty()) SAVE_IDLE else SAVE_INCOMPLETE_PREFIX + missingLabels.joinToString("、")

    /** 拦截提示：「还差：颜色、顺畅度」。 */
    fun missing(missingLabels: List<String>): String = MISSING_PREFIX + missingLabels.joinToString("、")

    /** 便后感受固定台词。 */
    fun feelingLine(feeling: Feeling): String = when (feeling) {
        Feeling.RELIEVED -> LINE_RELIEVED
        Feeling.SATISFIED -> LINE_SATISFIED
        Feeling.NEUTRAL -> LINE_NEUTRAL
        Feeling.INCOMPLETE -> LINE_INCOMPLETE
        Feeling.UNWELL -> LINE_UNWELL
    }

    /** 台词在 `RenderSpec.captionKey` 里使用的键。 */
    fun feelingLineKey(feeling: Feeling): String = when (feeling) {
        Feeling.RELIEVED -> "feeling_line_relieved"
        Feeling.SATISFIED -> "feeling_line_satisfied"
        Feeling.NEUTRAL -> "feeling_line_neutral"
        Feeling.INCOMPLETE -> "feeling_line_incomplete"
        Feeling.UNWELL -> "feeling_line_unwell"
    }

    /** 按 key 取文案（文案键与资源名同名，含台词键）。 */
    fun byKey(key: String): String? = STRING_RESOURCES[key]

    /** 需要与 `res/values/strings.xml` 逐字一致的条目（资源名 -> 文案）。 */
    val STRING_RESOURCES: Map<String, String> = linkedMapOf(
        "app_name" to APP_NAME,
        "home_empty" to HOME_EMPTY,
        "guide_shape" to GUIDE_SHAPE,
        "guide_color" to GUIDE_COLOR,
        "guide_ease" to GUIDE_EASE,
        "guide_feeling" to GUIDE_FEELING,
        "placeholder_unselected" to PLACEHOLDER_UNSELECTED,
        "save_idle" to SAVE_IDLE,
        "save_saving" to SAVE_SAVING,
        "save_success" to SAVE_SUCCESS,
        "draft_prompt" to DRAFT_PROMPT,
        "draft_continue" to DRAFT_CONTINUE,
        "draft_discard" to DRAFT_DISCARD,
        "duplicate_prompt" to DUPLICATE_PROMPT,
        "duplicate_another" to DUPLICATE_ANOTHER,
        "duplicate_edit_last" to DUPLICATE_EDIT_LAST,
        "duplicate_cancel" to DUPLICATE_CANCEL,
        "color_notice" to COLOR_NOTICE,
        "long_sit_hint" to LONG_SIT_HINT,
        "disclaimer" to DISCLAIMER,
        "stats_empty" to STATS_EMPTY,
        "sample_too_small" to SAMPLE_TOO_SMALL,
        "today_not_recorded" to TODAY_NOT_RECORDED,
        "missing_prefix" to MISSING_PREFIX,
        "time_after_now" to TIME_AFTER_NOW,
        "note_too_long" to NOTE_TOO_LONG,
        "scene_custom_hint" to SCENE_CUSTOM_HINT,
        "export_incomplete" to EXPORT_INCOMPLETE,
        "motion_reduced_hint" to MOTION_REDUCED_HINT,
        "unrecorded_scene" to UNRECORDED_SCENE,
        "data_unreadable" to DATA_UNREADABLE,
        "feeling_line_relieved" to LINE_RELIEVED,
        "feeling_line_satisfied" to LINE_SATISFIED,
        "feeling_line_neutral" to LINE_NEUTRAL,
        "feeling_line_incomplete" to LINE_INCOMPLETE,
        "feeling_line_unwell" to LINE_UNWELL,
        "save_failed" to SAVE_FAILED,
        "storage_full" to STORAGE_FULL,
        "today" to TODAY,
        "yesterday" to YESTERDAY,
        "supplement_feeling" to SUPPLEMENT_FEELING,
        "supplement_note" to SUPPLEMENT_NOTE,
        "sample_badge" to SAMPLE_BADGE,
        "sample_delete" to SAMPLE_DELETE,
        "share" to SHARE,
        "undo" to UNDO,
        "delete" to DELETE,
        "purge" to PURGE,
        "restore" to RESTORE,
        "confirm" to CONFIRM,
        "close" to CLOSE,
        "cancel" to CANCEL,
        "record_entry" to RECORD_ENTRY,
        "screen_calendar" to SCREEN_TIMELINE_CALENDAR,
        "screen_trash" to SCREEN_TRASH,
        "screen_stats" to SCREEN_STATS,
        "screen_profile" to SCREEN_PROFILE,
        "screen_settings" to SCREEN_SETTINGS,
        "screen_about" to SCREEN_ABOUT,
        "screen_policy" to SCREEN_POLICY,
        "screen_privacy" to SCREEN_PRIVACY,
        "screen_data" to SCREEN_DATA,
        "screen_preferences" to SCREEN_PREFERENCES,
        "stats_overview" to STATS_OVERVIEW,
        "stats_shape" to STATS_SHAPE,
        "stats_scene_ease" to STATS_SCENE_EASE,
        "stats_feeling" to STATS_FEELING,
        "range_7d" to RANGE_7D,
        "range_30d" to RANGE_30D,
        "stats_today_count" to STATS_TODAY_COUNT,
        "stats_week_count" to STATS_WEEK_COUNT,
        "stats_since_last" to STATS_SINCE_LAST,
        "stats_streak" to STATS_STREAK,
        "stats_streak_suffix" to STATS_STREAK_SUFFIX,
        "consent_summary" to CONSENT_SUMMARY,
        "consent_check_policy" to CONSENT_CHECK_POLICY,
        "consent_check_age" to CONSENT_CHECK_AGE,
        "consent_agree" to CONSENT_AGREE,
        "consent_decline" to CONSENT_DECLINE,
        "consent_view_policy" to CONSENT_VIEW_POLICY,
        "policy_text" to POLICY_TEXT,
        "revoke_title" to REVOKE_TITLE,
        "revoke_body" to REVOKE_BODY,
        "clear_all" to CLEAR_ALL,
        "clear_title" to CLEAR_TITLE,
        "clear_body" to CLEAR_BODY,
        "clear_check" to CLEAR_CHECK,
        "settings_record_mode" to SETTINGS_RECORD_MODE,
        "mode_visual" to MODE_VISUAL,
        "mode_list" to MODE_LIST,
        "settings_reduce_motion" to SETTINGS_REDUCE_MOTION,
        "settings_vibrate" to SETTINGS_VIBRATE,
        "settings_stats" to SETTINGS_STATS,
        "stats_confirm_title" to STATS_CONFIRM_TITLE,
        "stats_confirm_body" to STATS_CONFIRM_BODY,
        "stats_confirm_ok" to STATS_CONFIRM_OK,
        "share_card_title" to SHARE_CARD_TITLE,
        "share_card_note" to SHARE_CARD_NOTE,
        "share_card_scene_custom" to SHARE_CARD_SCENE_CUSTOM,
        "share_card_generate" to SHARE_CARD_GENERATE,
        "share_card_hint" to SHARE_CARD_HINT,
        "share_preview_title" to SHARE_PREVIEW_TITLE,
        "share_save_image" to SHARE_SAVE_IMAGE,
        "share_go_share" to SHARE_GO_SHARE,
        "share_saved" to SHARE_SAVED,
        "share_saved_as" to SHARE_SAVED_AS,
        "share_save_failed" to SHARE_SAVE_FAILED,
        "ip_empty_timeline_body" to IP_EMPTY_TIMELINE_BODY,
        "ip_empty_stats_body" to IP_EMPTY_STATS_BODY,
        "ip_empty_trash_body" to IP_EMPTY_TRASH_BODY,
        "export_title" to EXPORT_TITLE,
        "export_json" to EXPORT_JSON,
        "export_csv" to EXPORT_CSV,
        "delete_title" to DELETE_TITLE,
        "delete_body" to DELETE_BODY,
        "restore_title" to RESTORE_TITLE,
        "optional_title" to OPTIONAL_TITLE,
        "optional_confirm" to OPTIONAL_CONFIRM,
        "field_posture" to FIELD_POSTURE,
        "field_stool" to FIELD_STOOL,
        "field_scene" to FIELD_SCENE,
        "field_markers" to FIELD_MARKERS,
        "field_duration" to FIELD_DURATION,
        "field_note" to FIELD_NOTE,
        "field_occurred_at" to FIELD_OCCURRED_AT,
        "time_earlier_today" to TIME_EARLIER_TODAY,
        "time_yesterday" to TIME_YESTERDAY,
        "time_pick" to TIME_PICK,
        "add_shortcut" to ADD_SHORTCUT,
        "shortcut_short" to SHORTCUT_SHORT,
        "shortcut_long" to SHORTCUT_LONG,
        "shortcut_disabled" to SHORTCUT_DISABLED,
        "about_version" to ABOUT_VERSION,
        "about_contact" to ABOUT_CONTACT,
        "about_contact_value" to ABOUT_CONTACT_VALUE,
        "status_saved" to STATUS_SAVED,
        "sample_hint" to SAMPLE_HINT,
        "list_mode_section_optional" to LIST_MODE_SECTION_OPTIONAL,
        "a11y_selected" to A11Y_SELECTED,
        "a11y_not_selected" to A11Y_NOT_SELECTED,
        "data_unreadable_title" to DATA_UNREADABLE_TITLE,
        "data_unreadable_clear" to DATA_UNREADABLE_CLEAR,
        "data_unreadable_keep" to DATA_UNREADABLE_KEEP,
        "screen_timeline" to SCREEN_TIMELINE,
        "back" to BACK,
        "prev_month" to PREV_MONTH,
        "next_month" to NEXT_MONTH,
        "time_hour" to TIME_HOUR,
        "time_minute" to TIME_MINUTE,
        "deleted_one" to DELETED_ONE,
        "trash_empty" to TRASH_EMPTY,
        "consent_point_local" to CONSENT_POINT_LOCAL,
        "consent_point_offline" to CONSENT_POINT_OFFLINE,
        "consent_point_export" to CONSENT_POINT_EXPORT,
    )

    /** 全部固定文案 + 选项标签（违禁词扫描对象）。 */
    val allTexts: List<String>
        get() = buildList {
            addAll(STRING_RESOURCES.values)
            add(SAVE_INCOMPLETE_PREFIX)
            add(UNRECORDED_SCENE)
            addAll(Shape.entries.map { it.label })
            addAll(ColorTone.entries.map { it.label })
            addAll(Marker.entries.map { it.label })
            addAll(Ease.entries.map { it.label })
            addAll(DurationBucket.entries.map { it.label })
            addAll(Feeling.entries.map { it.label })
            addAll(Posture.entries.map { it.label })
            addAll(Stool.entries.map { it.label })
            addAll(Scene.entries.map { it.label })
        }
}
