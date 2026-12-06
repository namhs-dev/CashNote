package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.AppVersionInfo
import com.namhs.cashnote.domain.model.UpdateRequirement
import com.namhs.cashnote.testing.FakeAppVersionRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class CheckUpdateRequirementUseCaseTest {
    private val repository = FakeAppVersionRepository()
    private val checkUpdateRequirement = CheckUpdateRequirementUseCase(repository, CURRENT)

    private suspend fun requirementFor(min: Int, latest: Int): UpdateRequirement {
        repository.info = AppVersionInfo(minVersionCode = min, latestVersionCode = latest)
        return checkUpdateRequirement()
    }

    @Test
    fun belowMin_isRequired() = runTest {
        val requirement = requirementFor(min = CURRENT + 1, latest = CURRENT + 1)

        assertEquals(UpdateRequirement.REQUIRED, requirement)
    }

    @Test
    fun equalToMin_isNotRequired() = runTest {
        val requirement = requirementFor(min = CURRENT, latest = CURRENT)

        assertEquals(UpdateRequirement.NONE, requirement)
    }

    @Test
    fun belowLatest_isRecommended() = runTest {
        val requirement = requirementFor(min = CURRENT, latest = CURRENT + 1)

        assertEquals(UpdateRequirement.RECOMMENDED, requirement)
    }

    @Test
    fun equalToLatest_isNone() = runTest {
        val requirement = requirementFor(min = CURRENT - 1, latest = CURRENT)

        assertEquals(UpdateRequirement.NONE, requirement)
    }

    @Test
    fun belowBoth_requiredWins() = runTest {
        val requirement = requirementFor(min = CURRENT + 1, latest = CURRENT + 3)

        assertEquals(UpdateRequirement.REQUIRED, requirement)
    }

    @Test
    fun newerThanServer_isNone() = runTest {
        // 출시 전 빌드처럼 서버 기준보다 높은 버전
        val requirement = requirementFor(min = CURRENT - 2, latest = CURRENT - 1)

        assertEquals(UpdateRequirement.NONE, requirement)
    }

    @Test
    fun noVersionInfo_isNone() = runTest {
        repository.info = null

        assertEquals(UpdateRequirement.NONE, checkUpdateRequirement())
    }

    private companion object {
        const val CURRENT = 5
    }
}
