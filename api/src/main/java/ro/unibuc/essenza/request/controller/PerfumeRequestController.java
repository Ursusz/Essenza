package ro.unibuc.essenza.request.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.request.dto.NewPerfumeRequest;
import ro.unibuc.essenza.request.dto.PerfumeRequestView;
import ro.unibuc.essenza.request.service.PerfumeRequestService;

@RestController
@RequestMapping("/perfume-requests")
public class PerfumeRequestController {

    private final PerfumeRequestService requests;
    private final CurrentUser currentUser;

    public PerfumeRequestController(PerfumeRequestService requests, CurrentUser currentUser) {
        this.requests = requests;
        this.currentUser = currentUser;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PerfumeRequestView submit(@Valid @RequestBody NewPerfumeRequest request) {
        return requests.submit(currentUser.requireId(), request);
    }

    @GetMapping("/mine")
    public List<PerfumeRequestView> mine() {
        return requests.mine(currentUser.requireId());
    }
}
