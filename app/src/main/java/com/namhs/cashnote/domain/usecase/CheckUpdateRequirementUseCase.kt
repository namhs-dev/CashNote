package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.CurrentVersionCode
import com.namhs.cashnote.domain.model.UpdateRequirement
import com.namhs.cashnote.domain.repository.AppVersionRepository
import javax.inject.Inject

/**
 * 지금 버전과 서버의 버전 기준을 비교해 업데이트가 필요한지 정한다.
 *
 * 버전 기준을 받지 못하면 [UpdateRequirement.NONE]이다. 오프라인에서도 앱을 그대로 쓸 수 있어야 하기 때문이다.
 */
class CheckUpdateRequirementUseCase @Inject constructor(
    private val repository: AppVersionRepository,
    @CurrentVersionCode private val currentVersionCode: Int
) {
    suspend operator fun invoke(): UpdateRequirement {
        val info = repository.getAppVersionInfo() ?: return UpdateRequirement.NONE
        return when {
            currentVersionCode < info.minVersionCode -> UpdateRequirement.REQUIRED
            currentVersionCode < info.latestVersionCode -> UpdateRequirement.RECOMMENDED
            else -> UpdateRequirement.NONE
        }
    }
}
