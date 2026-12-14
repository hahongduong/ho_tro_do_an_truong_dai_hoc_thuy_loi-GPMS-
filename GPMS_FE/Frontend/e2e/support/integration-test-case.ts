import type { TestAnnotation } from '@playwright/test';

export type SecurityTechnique =
  | 'EP'
  | 'BVA'
  | 'DECISION_TABLE'
  | 'STATE_TRANSITION'
  | 'USE_CASE'
  | 'ERROR_GUESSING'
  | 'BRANCH_CONDITION'
  | 'INPUT_DOMAIN';

export interface ItcCaseInput {
  id: string;
  feature: string;
  module: string;
  sheet: string;
  fn: string;
  description: string;
  procedure: string;
  expected: string;
  precondition?: string;
}

export interface ItcCaseDefinition {
  id: string;
  feature: string;
  module: string;
  sheet: string;
  fn: string;
  title: string;
  annotation: TestAnnotation[];
}

export interface ItcSecCaseInput {
  id: string;
  feature: string;
  module: string;
  sheet: string;
  scenario: string;
  roleSession: string;
  technique: SecurityTechnique;
  given: string;
  when: string;
  then: string;
}

export interface ItcSecCaseDefinition {
  id: string;
  feature: string;
  module: string;
  sheet: string;
  scenario: string;
  title: string;
  annotation: TestAnnotation[];
}

export function defineItc(input: ItcCaseInput): ItcCaseDefinition {
  const payload = {
    id: input.id,
    feature: input.feature,
    module: input.module,
    sheet: input.sheet,
    fn: input.fn,
    description: input.description,
    procedure: input.procedure,
    expected: input.expected,
    precondition: input.precondition ?? 'N/A',
  };

  return {
    id: input.id,
    feature: input.feature,
    module: input.module,
    sheet: input.sheet,
    fn: input.fn,
    title: `${input.id} - ${input.description}`,
    annotation: [
      {
        type: 'ITC',
        description: JSON.stringify(payload),
      },
    ],
  };
}

export function defineItcSec(input: ItcSecCaseInput): ItcSecCaseDefinition {
  const payload = {
    id: input.id,
    feature: input.feature,
    module: input.module,
    sheet: input.sheet,
    scenario: input.scenario,
    roleSession: input.roleSession,
    technique: input.technique,
    given: input.given,
    when: input.when,
    then: input.then,
  };

  return {
    id: input.id,
    feature: input.feature,
    module: input.module,
    sheet: input.sheet,
    scenario: input.scenario,
    title: `${input.id} - ${input.scenario}`,
    annotation: [
      {
        type: 'ITC-SEC',
        description: JSON.stringify(payload),
      },
    ],
  };
}
