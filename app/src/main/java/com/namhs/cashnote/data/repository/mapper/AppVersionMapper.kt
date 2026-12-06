package com.namhs.cashnote.data.repository.mapper

import com.namhs.cashnote.data.remote.dto.AppVersionDto
import com.namhs.cashnote.domain.model.AppVersionInfo

fun AppVersionDto.toDomain(): AppVersionInfo = AppVersionInfo(
    minVersionCode = minVersionCode,
    latestVersionCode = latestVersionCode
)
