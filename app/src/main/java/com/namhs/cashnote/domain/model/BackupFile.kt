package com.namhs.cashnote.domain.model

/** 저장할 백업 파일 하나 */
data class BackupFile(
    /** 파일 선택창에 미리 넣을 이름. 예: pocketjangbu-backup-2026-12-11.json */
    val fileName: String,
    /** 파일 내용(JSON) */
    val content: String
)
