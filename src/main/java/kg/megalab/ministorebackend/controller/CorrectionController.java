package kg.megalab.ministorebackend.controller;

import jakarta.validation.Valid;
import kg.megalab.ministorebackend.dto.CorrectionReason;
import kg.megalab.ministorebackend.dto.CorrectionRequest;
import kg.megalab.ministorebackend.dto.CorrectionResponse;
import kg.megalab.ministorebackend.service.CorrectionService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/corrections")
public class CorrectionController {

    private final CorrectionService service;

    public CorrectionController(CorrectionService service) {
        this.service = service;
    }

    /** Допустимые причины для выпадающего списка в приложении. */
    @GetMapping("/reasons")
    public List<Map<String, String>> reasons() {
        return Arrays.stream(CorrectionReason.values())
                .map(r -> Map.of("code", r.name(), "label", r.label()))
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CorrectionResponse correct(@Valid @RequestBody CorrectionRequest request) {
        return service.correct(request);
    }
}