-- Enable pgcrypto extension for gen_random_uuid() function
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ============================================================================
-- GLOBAL ENTITIES
-- ============================================================================

-- Table: organizations
-- Purpose: Root tenant boundary representing companies or organizations in the platform.
CREATE TABLE organizations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(100) NOT NULL,
    slug VARCHAR(100) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Table: users
-- Purpose: Global user accounts across the platform. Email is case-insensitively unique.
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Enforce case-insensitive uniqueness on email addresses
CREATE UNIQUE INDEX uq_users_email_lower ON users (LOWER(email));

-- Table: memberships
-- Purpose: Associative entity linking global users to organizations with assigned RBAC roles.
CREATE TABLE memberships (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role VARCHAR(20) NOT NULL CHECK (role IN ('ADMIN', 'EDITOR', 'VIEWER')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_memberships_org_user UNIQUE (organization_id, user_id)
);

CREATE INDEX idx_memberships_user_id ON memberships(user_id);

-- ============================================================================
-- TENANT-SCOPED ENTITIES
-- ============================================================================

-- Table: projects
-- Purpose: Projects owned by a specific organization. Requires composite unique constraint on (id, organization_id)
-- to allow child tables to establish composite foreign keys for enforced tenant isolation.
CREATE TABLE projects (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    key VARCHAR(50) NOT NULL,
    description TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_projects_org_key UNIQUE (organization_id, key),
    CONSTRAINT uk_projects_id_org UNIQUE (id, organization_id)
);

CREATE INDEX idx_projects_org_id ON projects(organization_id);

-- Table: environments
-- Purpose: Deployment environments (e.g. dev, staging, prod) within a project. Uses composite FK (project_id, organization_id)
-- preventing an environment from ever pointing to a project in a different organization.
CREATE TABLE environments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL,
    organization_id UUID NOT NULL,
    name VARCHAR(50) NOT NULL,
    key VARCHAR(50) NOT NULL,
    api_key_prefix VARCHAR(12) NOT NULL,
    api_key_hash VARCHAR(64) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_environments_project FOREIGN KEY (project_id, organization_id)
        REFERENCES projects(id, organization_id) ON DELETE CASCADE,
    CONSTRAINT uk_environments_project_key UNIQUE (project_id, key),
    CONSTRAINT uk_environments_id_project UNIQUE (id, project_id)
);

CREATE INDEX idx_environments_org_id ON environments(organization_id);

-- Table: flags
-- Purpose: Feature flag definitions belonging to a project and tenant. Enforces composite FK against projects.
CREATE TABLE flags (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL,
    organization_id UUID NOT NULL,
    key VARCHAR(100) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    type VARCHAR(20) NOT NULL CHECK (type IN ('BOOLEAN', 'STRING', 'NUMERIC', 'JSON')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_flags_project FOREIGN KEY (project_id, organization_id)
        REFERENCES projects(id, organization_id) ON DELETE CASCADE,
    CONSTRAINT uk_flags_project_key UNIQUE (project_id, key),
    CONSTRAINT uk_flags_id_project UNIQUE (id, project_id)
);

CREATE INDEX idx_flags_org_id ON flags(organization_id);

-- Table: flag_environment_configs
-- Purpose: Evaluation state and value for a flag in a specific environment. Incorporates composite FKs
-- ensuring flag, environment, and project all belong to the identical organization.
-- Version column supports optimistic locking and ETag generation.
CREATE TABLE flag_environment_configs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id UUID NOT NULL,
    environment_id UUID NOT NULL,
    flag_id UUID NOT NULL,
    organization_id UUID NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    value TEXT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_fec_project FOREIGN KEY (project_id, organization_id)
        REFERENCES projects(id, organization_id) ON DELETE CASCADE,
    CONSTRAINT fk_fec_flag FOREIGN KEY (flag_id, project_id)
        REFERENCES flags(id, project_id) ON DELETE CASCADE,
    CONSTRAINT fk_fec_environment FOREIGN KEY (environment_id, project_id)
        REFERENCES environments(id, project_id) ON DELETE CASCADE,
    CONSTRAINT uk_flag_env_config UNIQUE (flag_id, environment_id)
);

CREATE INDEX idx_fec_org_id ON flag_environment_configs(organization_id);
CREATE INDEX idx_fec_env_id ON flag_environment_configs(environment_id);
