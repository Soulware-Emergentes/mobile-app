package com.soulware.sgt.plots.domain.ports

import com.soulware.sgt.beneficiaries.domain.model.LegalDocument
import com.soulware.sgt.plots.domain.model.BoundingBox
import com.soulware.sgt.plots.domain.model.NewPlot
import com.soulware.sgt.plots.domain.model.PlotsInView
import com.soulware.sgt.plots.domain.model.RegisteredPlot
import com.soulware.sgt.plots.domain.model.RegistrationResult
import com.soulware.sgt.shared.domain.Outcome

/** sgt's register of plots, which validates each one, overlaps included, as it is registered. */
interface PlotRegistry {

    suspend fun register(plot: NewPlot): RegistrationResult

    suspend fun byId(id: String): Outcome<RegisteredPlot>

    /** @return the plot the holder of `document` owns, null when they own none */
    suspend fun ofOwner(document: LegalDocument): Outcome<RegisteredPlot?>

    /** @return the registered plots touching `box` */
    suspend fun within(box: BoundingBox): Outcome<PlotsInView>
}
