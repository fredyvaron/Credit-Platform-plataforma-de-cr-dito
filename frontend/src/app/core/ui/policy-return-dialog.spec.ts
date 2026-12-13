import { policyReturnMessages } from './policy-return-dialog';

describe('policyReturnMessages', () => {
  it('splits, trims and removes repeated rule messages', () => {
    expect(
      policyReturnMessages(
        'Debe tener al menos 18 años. | Ingreso inferior al mínimo. | Debe tener al menos 18 años.',
      ),
    ).toEqual(['Debe tener al menos 18 años.', 'Ingreso inferior al mínimo.']);
  });

  it('returns no messages when there is no reason', () => {
    expect(policyReturnMessages(null)).toEqual([]);
    expect(policyReturnMessages('  ')).toEqual([]);
  });
});
