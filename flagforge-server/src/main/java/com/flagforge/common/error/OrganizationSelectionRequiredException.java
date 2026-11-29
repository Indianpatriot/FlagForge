package com.flagforge.common.error;

import com.flagforge.identity.dto.OrganizationSummary;
import org.springframework.http.HttpStatus;

import java.util.List;

public class OrganizationSelectionRequiredException extends AppException {

    private final List<OrganizationSummary> organizations;

    public OrganizationSelectionRequiredException(List<OrganizationSummary> organizations) {
        super("Multiple organizations found. Please select an organizationId.", HttpStatus.CONFLICT);
        this.organizations = organizations;
    }

    public List<OrganizationSummary> getOrganizations() {
        return organizations;
    }
}
