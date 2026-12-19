package com.furnitureshop.material;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import com.furnitureshop.user.UserRepository;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class MaterialService {

    private final MaterialRepository materialRepository;
    private final UserRepository userRepository;
    private final BranchRepository branchRepository;

    public MaterialService(
            MaterialRepository materialRepository,
            UserRepository userRepository,
            BranchRepository branchRepository
    ) {
        this.materialRepository = materialRepository;
        this.userRepository = userRepository;
        this.branchRepository = branchRepository;
    }

    private User getCurrentUser(String username) {

        return userRepository.findByUsername(username)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User not found or inactive"
                ));
    }

    private Branch getAccessibleBranch(
            User user,
            Long branchId
    ) {

        if (user.getRole() != Role.ADMIN) {

            if (user.getBranch() == null ||
                    !user.getBranch().getId().equals(branchId)) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Access denied for this branch"
                );
            }
        }

        return branchRepository.findById(branchId)
                .filter(Branch::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Branch not found or inactive"
                ));
    }

    @Transactional
    public MaterialResponse createMaterial(
            CreateMaterialRequest request,
            String username
    ) {

        User currentUser = getCurrentUser(username);

        if (currentUser.getRole() != Role.ADMIN &&
                currentUser.getRole() != Role.BRANCH_MANAGER) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot create materials"
            );
        }

        Branch branch = getAccessibleBranch(
                currentUser,
                request.branchId()
        );

        boolean exists = materialRepository
                .existsByBranch_IdAndNameAndBrandAndSpecificationAndUnit(
                        branch.getId(),
                        request.name().strip(),
                        request.brand().strip(),
                        request.specification().strip(),
                        request.unit().strip()
                );

        if (exists) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Material already exists in this branch"
            );
        }

        Material material = new Material(
                request.name().strip(),
                request.brand().strip(),
                request.specification().strip(),
                request.unit().strip(),
                request.price(),
                request.stock(),
                branch,
                currentUser
        );

        Material savedMaterial =
                materialRepository.save(material);

        return MaterialResponse.from(savedMaterial);
    }

    @Transactional
    public MaterialResponse updateMaterial(
            Long id,
            UpdateMaterialRequest request,
            String username
    ) {

        User currentUser = getCurrentUser(username);

        if (currentUser.getRole() != Role.ADMIN &&
                currentUser.getRole() != Role.BRANCH_MANAGER) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot update materials"
            );
        }

        Branch branch = getAccessibleBranch(
                currentUser,
                request.branchId()
        );

        Material material = materialRepository
                .findByIdAndBranch_Id(id, branch.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Material not found"
                ));

        if (!material.getVersion().equals(request.version())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Material has been updated by another user"
            );
        }

        boolean duplicate = materialRepository
                .existsByBranch_IdAndNameAndBrandAndSpecificationAndUnitAndIdNot(
                        material.getBranch().getId(),
                        request.name().strip(),
                        request.brand().strip(),
                        request.specification().strip(),
                        request.unit().strip(),
                        id
                );

        if (duplicate) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Material already exists in this branch"
            );
        }

        material.updateMaterial(
                request.name().strip(),
                request.brand().strip(),
                request.specification().strip(),
                request.unit().strip(),
                request.price(),
                request.stock(),
                currentUser
        );

        try {
            Material savedMaterial = materialRepository.saveAndFlush(material);
            return MaterialResponse.from(savedMaterial);
        } catch (OptimisticLockingFailureException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Material has been updated by another user",
                    exception
            );
        }
    }

    @Transactional(readOnly = true)
    public List<MaterialResponse> getMaterialsByBranch(
            Long branchId,
            String username
    ) {

        User currentUser = getCurrentUser(username);

        Branch branch = getAccessibleBranch(
                currentUser,
                branchId
        );

        return materialRepository
                .findByBranch_Id(branch.getId())
                .stream()
                .map(MaterialResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public MaterialResponse getMaterialById(
            Long id,
            Long branchId,
            String username
    ) {

        User currentUser = getCurrentUser(username);

        Branch branch = getAccessibleBranch(
                currentUser,
                branchId
        );

        Material material = materialRepository
                .findByIdAndBranch_Id(id, branch.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Material not found"
                ));

        return MaterialResponse.from(material);
    }
}