package com.farmabook.farmAbook.cultivation.service;

import com.farmabook.farmAbook.cultivation.entity.ParcelCropCycle;
import com.farmabook.farmAbook.cultivation.repository.CropReturnRepository;
import com.farmabook.farmAbook.cultivation.repository.InvestmentRepository;
import com.farmabook.farmAbook.cultivation.repository.ParcelCropCycleRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps the totals stored on a crop cycle in step with its investments and returns. */
@Service
public class CropCycleTotalsService {

    private final InvestmentRepository investmentRepository;
    private final CropReturnRepository cropReturnRepository;
    private final ParcelCropCycleRepository parcelCropCycleRepository;

    public CropCycleTotalsService(InvestmentRepository investmentRepository,
                                  CropReturnRepository cropReturnRepository,
                                  ParcelCropCycleRepository parcelCropCycleRepository) {
        this.investmentRepository = investmentRepository;
        this.cropReturnRepository = cropReturnRepository;
        this.parcelCropCycleRepository = parcelCropCycleRepository;
    }

    // Call after an investment, worker payment or return changes. Does nothing for legacy investments (no cycle).
    @Transactional
    public void recalculate(ParcelCropCycle cycle) {
        if (cycle == null) return;
        CropReturnRepository.Totals returns = cropReturnRepository.sumByCycle(cycle.getCycleId());
        cycle.setTotalInvestment(investmentRepository.sumByCropCycle_CycleId(cycle.getCycleId()));
        cycle.setRemainingInvestment(investmentRepository.sumRemainingByCycle(cycle.getCycleId()));
        cycle.setTotalReturns(returns.getAmount());
        cycle.setTotalProduction(returns.getQuantity());
        parcelCropCycleRepository.save(cycle);
    }
}
