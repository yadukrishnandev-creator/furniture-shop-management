package com.furnitureshop.material;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/materials")
public class MaterialController {

    private final MaterialService materialService;

    public MaterialController(MaterialService materialService) {
        this.materialService = materialService;
    }

    // Create a new material
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MaterialResponse createMaterial(
            @Valid @RequestBody CreateMaterialRequest request,
            Principal principal
    ) {
        return materialService.createMaterial(
                request,
                principal.getName()
        );
    }

    // Get all materials belonging to a branch
    @GetMapping
    public List<MaterialResponse> getMaterialsByBranch(
            @RequestParam("branchId") Long branchId,
            Principal principal
    ) {
        return materialService.getMaterialsByBranch(
                branchId,
                principal.getName()
        );
    }

    // Get a specific material by ID
    @GetMapping("/{id}")
    public MaterialResponse getMaterialById(
            @PathVariable("id") Long id,
            @RequestParam("branchId") Long branchId,
            Principal principal
    ) {
        return materialService.getMaterialById(
                id,
                branchId,
                principal.getName()
        );
    }

    // Update an existing material
    @PutMapping("/{id}")
    public MaterialResponse updateMaterial(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateMaterialRequest request,
            Principal principal
    ) {
        return materialService.updateMaterial(
                id,
                request,
                principal.getName()
        );
    }
}