package com.medrdv.rendezvous.controller;

import com.medrdv.rendezvous.dto.CreateRendezvousRequest;
import com.medrdv.rendezvous.dto.RendezvousDetailDto;
import com.medrdv.rendezvous.dto.RendezvousDto;
import com.medrdv.rendezvous.service.RendezvousService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/rendezvous")
public class RendezvousController {

    private final RendezvousService service;
    private final com.medrdv.rendezvous.query.RendezvousQueryService queries;

    public RendezvousController(RendezvousService service,com.medrdv.rendezvous.query.RendezvousQueryService queries) {
        this.service = service;this.queries=queries;
    }

    @PostMapping
    public ResponseEntity<RendezvousDto> creer(
            @Valid @RequestBody CreateRendezvousRequest request,
            @RequestHeader("idempotencyKey") String idempotencyKey) {

        RendezvousDto saved = service.creer(request, idempotencyKey);

        return ResponseEntity
                .accepted()
                .location(ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}").buildAndExpand(saved.id()).toUri())
                .body(saved);
    }

    @GetMapping
    public java.util.List<RendezvousDto> lister() { return queries.lister(); }

    @GetMapping("/{id}")
    public RendezvousDto obtenir(@PathVariable("id") Long id) {
        return queries.obtenir(id);
    }

    @GetMapping("/{id}/detail")
    public RendezvousDetailDto obtenirDetail(
            @PathVariable("id") Long id) {
        return queries.obtenirDetail(id);
    }
}
