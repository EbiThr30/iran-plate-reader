package com.example.iranplatereader.core.pipeline

import com.example.iranplatereader.core.fusion.TemporalFusion
import com.example.iranplatereader.core.fusion.TemporalFusionOutcome
import com.example.iranplatereader.core.fusion.TemporalObservation
import com.example.iranplatereader.core.fusion.VehicleFrameEvidence

/** The existing fusion retains disagreement, raw alternatives and character uncertainty. */
class TemporalTrackFusion(private val fusion: TemporalFusion = TemporalFusion()) : TrackFusion {
    override fun fuse(plates: List<PlateEvidence>): TemporalFusionOutcome =
        fusion.fuse(plates.temporalObservations())
}

/** Selection is independent from the winning reading; IDs refer only to supplied evidence. */
class TemporalBestEvidenceSelector(
    private val fusion: TemporalFusion = TemporalFusion(),
) : BestEvidenceSelector {
    override fun select(vehicles: List<VehicleEvidence>, plates: List<PlateEvidence>): BestEvidence {
        val outcome = fusion.fuse(
            plates.temporalObservations(),
            vehicles.map {
                VehicleFrameEvidence(it.vehicle.trackId, it.frame.timestamp, it.frame.id, it.quality)
            },
        )
        val observationId = outcome.bestPlateObservationId
        return BestEvidence(
            outcome.bestVehicleFrame?.evidenceId,
            observationId,
            observationId?.let { id ->
                plates.singleOrNull { it.observation?.id == id }?.crop?.id
            },
        )
    }
}

private fun List<PlateEvidence>.temporalObservations(): List<TemporalObservation> =
    mapNotNull { evidence ->
        evidence.observation?.let { TemporalObservation(it, evidence.quality) }
    }
