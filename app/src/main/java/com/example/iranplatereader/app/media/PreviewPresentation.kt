package com.example.iranplatereader.app.media

/** Explicit local-input dismissal is offered only when the decoder is not running or pausing. */
internal fun canDismissPreview(status: DecodeStatus): Boolean =
    status == DecodeStatus.IDLE || status == DecodeStatus.COMPLETE || status == DecodeStatus.ERROR

/** A finished or failed preview cannot use an ordinary decode resume. */
internal fun showPreviewResumeStatus(status: DecodeStatus): Boolean =
    status != DecodeStatus.COMPLETE && status != DecodeStatus.ERROR
