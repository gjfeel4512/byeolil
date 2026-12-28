package com.byeolil.web;

import com.byeolil.domain.BatchRun;
import com.byeolil.domain.SafetyCase;
import com.byeolil.mapper.CaseMapper;
import com.byeolil.mapper.SystemMapper;
import com.byeolil.service.EvaluationService;
import com.byeolil.service.SimulationService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    public record Status(LocalDateTime now, LocalDate nextBatchDate, LocalDate dataEnd, LocalDate evalStart,
                         LocalDate evalEnd, BatchRun lastBatch) {
    }

    private final SimulationService simulation;
    private final EvaluationService evaluation;
    private final SystemMapper system;
    private final CaseMapper cases;

    public AdminController(SimulationService simulation, EvaluationService evaluation, SystemMapper system,
                           CaseMapper cases) {
        this.simulation = simulation;
        this.evaluation = evaluation;
        this.system = system;
        this.cases = cases;
    }

    @GetMapping("/status")
    public Status status() {
        var s = simulation.state();
        return new Status(s.clockNow(), simulation.nextBatchDate(), s.dataEnd(), s.evalStart(), s.evalEnd(),
                system.lastBatch());
    }

    @GetMapping("/cases")
    public List<SafetyCase> cases() {
        return cases.findRecent();
    }

    @GetMapping("/evaluation")
    public List<EvaluationService.Score> evaluation() {
        return evaluation.evaluate();
    }

    @PostMapping("/next-day")
    public BatchRun nextDay() {
        return simulation.nextDay();
    }

    @PostMapping("/advance")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void advance(@RequestParam @Min(1) @Max(24) int hours) {
        simulation.advance(hours);
    }

    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset() {
        simulation.reset();
    }
}
