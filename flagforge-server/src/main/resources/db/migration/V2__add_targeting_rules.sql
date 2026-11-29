-- Migration V2: Add targeting rules JSONB column to flag_environment_configs
ALTER TABLE flag_environment_configs
ADD COLUMN rules JSONB NOT NULL DEFAULT '[]'::jsonb;

-- Comment describing the rules structure
COMMENT ON COLUMN flag_environment_configs.rules IS 'Ordered list of targeting rules with conditions, rollout percentage, and return value';
