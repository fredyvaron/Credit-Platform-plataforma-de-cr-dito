import { Injectable, computed, signal } from '@angular/core';
import {
  Client,
  ClientContactRequest,
  ClientRequest,
  ClientSegment,
  ClientSegmentAuditEvent,
  ClientSegmentRequest,
  CoDebtor,
  CoDebtorRequest,
  ComplianceReviewRequest,
  CreateCreditRequest,
  Credit,
  CreditDocument,
  CreditDocumentType,
  DisbursementRequest,
  Employee,
  EmployeeRequest,
  ManualRiskRequest,
  Office,
  OrganizationProfile,
  OrganizationProfileRequest,
  Policy,
  PolicyAuditEvent,
  PolicyRequest,
  RiskEvaluation,
  RiskLevel,
  Role,
  Session,
} from '../models/models';
import { createDemoData } from './demo-data';
import { annualRateForRisk, calculateFinancialPlan } from '../finance';

@Injectable({ providedIn: 'root' })
export class DemoStore {
  private readonly data = createDemoData();
  private readonly officesState = signal<Office[]>(this.data.offices);
  private readonly clientsState = signal<Client[]>(this.data.clients);
  private readonly clientSegmentAuditsState = signal<ClientSegmentAuditEvent[]>([]);
  private readonly employeesState = signal<Employee[]>(this.data.employees);
  private readonly policyState = signal<Policy | null>(this.data.policies[0] ?? null);
  private readonly policyAuditsState = signal<PolicyAuditEvent[]>([]);
  private readonly profileState = signal<OrganizationProfile>(this.data.organizationProfile);
  private readonly creditsState = signal<Credit[]>(this.data.credits);
  private readonly risksState = signal<RiskEvaluation[]>(this.data.riskEvaluations);
  private readonly creditDocumentsState = signal<Map<number, CreditDocument[]>>(new Map());
  private readonly documentContents = new Map<string, Blob>();
  private nextClientId = 100;
  private nextClientSegmentAuditId = 1;
  private nextEmployeeId = Math.max(...this.data.employees.map((employee) => employee.id)) + 1;
  private nextCreditId = 100;
  private nextRiskId = 100;
  private nextRuleId = 100;
  private nextPolicyId = 100;

  readonly offices = this.officesState.asReadonly();
  readonly clients = this.clientsState.asReadonly();
  readonly clientSegmentAudits = this.clientSegmentAuditsState.asReadonly();
  readonly employees = this.employeesState.asReadonly();
  readonly policy = this.policyState.asReadonly();
  readonly credits = this.creditsState.asReadonly();
  readonly organizationProfile = this.profileState.asReadonly();
  readonly riskEvaluations = this.risksState.asReadonly();

  readonly officeNames = computed(
    () => new Map(this.officesState().map((office) => [office.id, office.name])),
  );

  officeById(id: number): Office | undefined {
    return this.officesState().find((office) => office.id === id);
  }

  createClient(request: ClientRequest, session: Session): Client {
    if (session.role !== 'ASESOR_COMERCIAL') {
      throw new Error('Solo ASESOR_COMERCIAL puede crear clientes.');
    }
    const client: Client = {
      id: this.nextClientId++,
      documentNumber: request.documentNumber.trim(),
      fullName: request.fullName.trim(),
      email: request.email.trim(),
      phone: request.phone.trim(),
      segment: 'STANDARD',
      officeId: request.officeId,
      birthDate: request.clientType === 'PERSONA_JURIDICA' ? null : request.birthDate,
      clientType: request.clientType,
    };
    this.clientsState.update((clients) => [client, ...clients]);
    return client;
  }

  updateClientContact(id: number, request: ClientContactRequest, session: Session): Client {
    if (session.role !== 'ASESOR_COMERCIAL') {
      throw new Error('Solo ASESOR_COMERCIAL puede actualizar el contacto del cliente.');
    }
    const client = this.findClient(id);
    const updated = {
      ...client,
      email: request.email.trim(),
      phone: request.phone.trim(),
    };
    this.replaceClient(updated);
    return updated;
  }

  registerClientBirthDate(id: number, birthDate: string, session: Session): Client {
    if (session.role !== 'ASESOR_COMERCIAL') {
      throw new Error('Solo ASESOR_COMERCIAL puede registrar la fecha de nacimiento.');
    }
    const client = this.findClient(id);
    if (client.clientType === 'PERSONA_JURIDICA') {
      throw new Error('Una persona jurídica no tiene fecha de nacimiento.');
    }
    if (client.birthDate) {
      throw new Error('El cliente ya tiene fecha de nacimiento registrada.');
    }
    const updated = { ...client, birthDate };
    this.replaceClient(updated);
    return updated;
  }

  updateClientSegment(id: number, request: ClientSegmentRequest, session: Session): Client {
    if (session.role !== 'GERENTE_RIESGO') {
      throw new Error('Solo GERENTE_RIESGO puede cambiar el segmento del cliente.');
    }
    if (!request.reason.trim()) {
      throw new Error('El cambio de segmento requiere un motivo.');
    }
    const client = this.findClient(id);
    if (client.segment !== request.segment) {
      const updated = { ...client, segment: request.segment };
      this.replaceClient(updated);
      this.clientSegmentAuditsState.update((audits) => [
        {
          id: this.nextClientSegmentAuditId++,
          clientId: id,
          previousSegment: client.segment,
          newSegment: request.segment,
          changedBy: session.username,
          reason: request.reason.trim(),
          changedAt: new Date().toISOString(),
        },
        ...audits,
      ]);
      return updated;
    }
    return client;
  }

  clientSegmentAuditsFor(id: number, session: Session): ClientSegmentAuditEvent[] {
    if (session.role !== 'GERENTE_RIESGO' && session.role !== 'AUDITOR') {
      throw new Error('No tienes permiso para consultar la auditoría de segmentos.');
    }
    return this.clientSegmentAuditsState().filter((audit) => audit.clientId === id);
  }

  createEmployee(request: EmployeeRequest, session: Session): Employee {
    this.requireEmployeeManager(session);
    this.validateAssignableEmployeeRole(request.role);
    if (
      this.employeesState().some((employee) => employee.documentNumber === request.documentNumber)
    ) {
      throw new Error('Ya existe un empleado con ese documento.');
    }
    const employee: Employee = {
      id: this.nextEmployeeId++,
      ...request,
      documentNumber: request.documentNumber.trim(),
      fullName: request.fullName.trim(),
      branchName: request.branchName.trim(),
      active: true,
      deactivatedBy: null,
      deactivatedAt: null,
    };
    this.employeesState.update((employees) => [employee, ...employees]);
    return employee;
  }

  updateEmployee(id: number, request: EmployeeRequest, session: Session): Employee {
    this.requireEmployeeManager(session);
    const existing = this.findEmployee(id);
    if (existing.role !== request.role) {
      this.validateAssignableEmployeeRole(request.role);
    }
    if (
      this.employeesState().some(
        (employee) => employee.id !== id && employee.documentNumber === request.documentNumber,
      )
    ) {
      throw new Error('Ya existe un empleado con ese documento.');
    }
    const updated: Employee = {
      ...existing,
      ...request,
      documentNumber: request.documentNumber.trim(),
      fullName: request.fullName.trim(),
      branchName: request.branchName.trim(),
    };
    this.replaceEmployee(updated);
    return updated;
  }

  deactivateEmployee(id: number, session: Session): Employee {
    this.requireEmployeeManager(session);
    const employee = this.findEmployee(id);
    if (!employee.active) {
      throw new Error('El empleado ya está dado de baja.');
    }
    const updated: Employee = {
      ...employee,
      active: false,
      deactivatedBy: session.username,
      deactivatedAt: new Date().toISOString(),
    };
    this.replaceEmployee(updated);
    return updated;
  }

  createCredit(request: CreateCreditRequest, session: Session): Credit {
    const client = this.clientsState().find((item) => item.id === request.clientId);
    if (!client) {
      throw new Error('El cliente seleccionado no existe en los datos demo.');
    }
    const office = this.officeById(client.officeId);
    if (!office) {
      throw new Error('El cliente no tiene una oficina demo válida.');
    }
    const credit: Credit = {
      id: this.nextCreditId++,
      clientId: client.id,
      requestedAmount: request.requestedAmount,
      termMonths: request.termMonths,
      status: 'PENDING_RISK',
      createdBy: session.username,
      riskScore: null,
      riskResult: null,
      clientRiskLevel: null,
      riskEvaluationId: null,
      officeId: office.id,
      officeCode: office.code,
      officeRiskLevel: office.riskLevel,
      requiredApprovalRole: null,
      approvalOfficeScoped: false,
      approvedBy: null,
      approvalReason: null,
      overrideApplied: false,
      approvedAt: null,
      rejectedBy: null,
      rejectedAt: null,
      rejectionReason: null,
      disbursedBy: null,
      disbursedAt: null,
      disbursementBankName: null,
      disbursementAccountType: null,
      maskedDisbursementAccountNumber: null,
      disbursementReference: null,
      netDisbursementAmount: null,
      amortizationMethod: request.amortizationMethod ?? null,
      annualInterestRate: null,
      totalInterest: null,
      totalPayable: null,
      firstDueDate: null,
      finalDueDate: null,
      planFrozenAt: null,
      monthlyIncome: request.monthlyIncome,
      otherMonthlyObligations: request.otherMonthlyObligations,
      incomeProofReference: request.incomeProofReference.trim() || null,
      applicantPep: request.pep,
      applicantForeignTaxResident: request.foreignTaxResident,
      coDebtor: request.coDebtor ? this.toCoDebtor(request.coDebtor) : null,
      monthlyPayment: null,
      paymentToIncomeRatio: null,
      debtToIncomeRatio: null,
      financialDecision: null,
      financialEvaluationReason: null,
      policyMinimumMonthlyIncome: null,
      policyMaxPaymentToIncomeRatio: null,
      policyMaxDebtToIncomeRatio: null,
      policyRequireCodebtorBelowMinimumIncome: false,
      complianceRequired: false,
      complianceStatus: 'NOT_REQUIRED',
      complianceReviewedBy: null,
      complianceReviewedAt: null,
      complianceNotes: null,
      installments: [],
    };
    this.creditsState.update((credits) => [credit, ...credits]);
    return this.evaluate(credit, client.segment);
  }

  addCoDebtor(id: number, request: CoDebtorRequest, session: Session): Credit {
    const credit = this.findCredit(id);
    if (credit.status !== 'PENDING_CO_DEBTOR') {
      throw new Error('Solo se puede registrar codeudor en una solicitud pendiente de codeudor.');
    }
    if (session.role === 'ASESOR_COMERCIAL' && credit.createdBy !== session.username) {
      throw new Error('Solo el asesor que creó la solicitud puede registrar el codeudor.');
    }
    if (!request.consent) {
      throw new Error('El codeudor debe autorizar expresamente su evaluación.');
    }
    const updated: Credit = {
      ...credit,
      coDebtor: this.toCoDebtor(request),
    };
    const evaluated = this.applyFinancialEvaluation(updated);
    this.replaceCredit(evaluated);
    return evaluated;
  }

  reviewCompliance(id: number, request: ComplianceReviewRequest, session: Session): Credit {
    if (session.role !== 'OFICIAL_CUMPLIMIENTO') {
      throw new Error('Solo el oficial de cumplimiento puede emitir el dictamen.');
    }
    const credit = this.findCredit(id);
    if (credit.status !== 'UNDER_COMPLIANCE_REVIEW' || credit.complianceStatus !== 'PENDING') {
      throw new Error('La solicitud no está pendiente de revisión de cumplimiento.');
    }
    if (request.decision === 'REJECTED' && !request.notes?.trim()) {
      throw new Error('El rechazo de cumplimiento requiere un motivo.');
    }
    const updated: Credit = {
      ...credit,
      status: request.decision === 'APPROVED' ? 'UNDER_RISK_REVIEW' : 'REJECTED',
      complianceStatus: request.decision,
      complianceReviewedBy: session.username,
      complianceReviewedAt: new Date().toISOString(),
      complianceNotes: request.notes?.trim() || null,
    };
    this.replaceCredit(updated);
    return updated;
  }

  retryRisk(id: number, session: Session): Credit {
    const credit = this.findCredit(id);
    if (credit.status !== 'PENDING_RISK') {
      throw new Error('Solo se puede reintentar una solicitud pendiente de riesgo.');
    }
    if (session.role === 'ASESOR_COMERCIAL' && credit.createdBy !== session.username) {
      throw new Error('Solo el asesor que creó la solicitud puede reintentar la evaluación.');
    }
    const client = this.clientsState().find((item) => item.id === credit.clientId);
    if (!client) {
      throw new Error('No se encontró el cliente de la solicitud demo.');
    }
    return this.evaluate(credit, client.segment);
  }

  approve(id: number, session: Session, reason: string | null): Credit {
    const credit = this.findCredit(id);
    if (credit.status !== 'UNDER_RISK_REVIEW' || !credit.requiredApprovalRole) {
      throw new Error('La solicitud no puede aprobarse en su estado actual.');
    }
    if (credit.financialDecision !== 'PASS') {
      throw new Error('La solicitud no tiene una evaluación de capacidad de pago aprobada.');
    }
    if (credit.complianceRequired && credit.complianceStatus !== 'APPROVED') {
      throw new Error('La solicitud requiere un dictamen favorable de cumplimiento.');
    }
    const override = session.role !== credit.requiredApprovalRole;
    if (override && session.role !== 'GERENTE_RIESGO') {
      throw new Error(`La solicitud requiere el rol ${credit.requiredApprovalRole}.`);
    }
    if (credit.approvalOfficeScoped && credit.officeCode !== session.officeCode && !override) {
      throw new Error(`La solicitud requiere aprobación de la oficina ${credit.officeCode}.`);
    }
    if (override && !reason?.trim()) {
      throw new Error('La anulación de la regla requiere un motivo.');
    }
    const approvedAt = new Date();
    const plan =
      credit.amortizationMethod && credit.annualInterestRate !== null
        ? calculateFinancialPlan(
            credit.requestedAmount,
            credit.termMonths,
            credit.annualInterestRate,
            credit.amortizationMethod,
            approvedAt,
          )
        : null;
    const updated: Credit = {
      ...credit,
      status: 'APPROVED',
      approvedBy: session.username,
      approvalReason: override ? (reason?.trim() ?? null) : null,
      overrideApplied: override,
      approvedAt: approvedAt.toISOString(),
      planFrozenAt: plan ? approvedAt.toISOString() : null,
      ...(plan ?? {}),
    };
    this.replaceCredit(updated);
    return updated;
  }

  reject(id: number, session: Session, reason: string): Credit {
    const credit = this.findCredit(id);
    if (credit.status === 'DISBURSED') {
      throw new Error('No se puede rechazar una solicitud desembolsada.');
    }
    if (credit.status === 'REJECTED') {
      throw new Error('La solicitud ya fue rechazada.');
    }
    if (credit.status === 'APPROVED' && session.role !== 'GERENTE_RIESGO') {
      throw new Error('Solo GERENTE_RIESGO puede rechazar una solicitud aprobada.');
    }
    if (!reason.trim()) {
      throw new Error('El motivo de rechazo es obligatorio.');
    }
    const updated: Credit = {
      ...credit,
      status: 'REJECTED',
      rejectedBy: session.username,
      rejectedAt: new Date().toISOString(),
      rejectionReason: reason.trim(),
    };
    this.replaceCredit(updated);
    return updated;
  }

  disburse(id: number, request: DisbursementRequest, username: string): Credit {
    const credit = this.findCredit(id);
    if (credit.status !== 'APPROVED') {
      throw new Error('Solo se puede desembolsar una solicitud aprobada.');
    }
    const accountNumber = request.accountNumber?.trim() || null;
    const updated: Credit = {
      ...credit,
      status: 'DISBURSED',
      disbursedBy: username,
      disbursedAt: new Date().toISOString(),
      disbursementBankName: request.bankName?.trim() || null,
      disbursementAccountType: request.accountType,
      maskedDisbursementAccountNumber: accountNumber ? `**** ${accountNumber.slice(-4)}` : null,
      disbursementReference: request.transactionReference?.trim() || null,
      netDisbursementAmount: request.netAmount,
    };
    this.replaceCredit(updated);
    return updated;
  }

  documentsForCredit(id: number): CreditDocument[] {
    this.findCredit(id);
    return this.creditDocumentsState().get(id) ?? [];
  }

  async uploadDocument(
    id: number,
    type: CreditDocumentType,
    file: File,
    username: string,
  ): Promise<CreditDocument> {
    this.findCredit(id);
    if (file.size === 0 || file.size > 5 * 1024 * 1024) {
      throw new Error('El archivo debe tener contenido y no superar 5 MB.');
    }
    const bytes = new Uint8Array(await file.slice(0, 8).arrayBuffer());
    const extension = file.name.split('.').at(-1)?.toLowerCase();
    const isPdf =
      extension === 'pdf' &&
      bytes.length >= 5 &&
      bytes[0] === 0x25 &&
      bytes[1] === 0x50 &&
      bytes[2] === 0x44 &&
      bytes[3] === 0x46 &&
      bytes[4] === 0x2d;
    const isPng =
      extension === 'png' &&
      bytes.length >= 8 &&
      bytes[0] === 0x89 &&
      bytes[1] === 0x50 &&
      bytes[2] === 0x4e &&
      bytes[3] === 0x47 &&
      bytes[4] === 0x0d &&
      bytes[5] === 0x0a &&
      bytes[6] === 0x1a &&
      bytes[7] === 0x0a;
    const isJpeg =
      (extension === 'jpg' || extension === 'jpeg') &&
      bytes.length >= 3 &&
      bytes[0] === 0xff &&
      bytes[1] === 0xd8 &&
      bytes[2] === 0xff;
    if (!isPdf && !isPng && !isJpeg) {
      throw new Error('El archivo debe tener una firma binaria válida de PDF, JPG, JPEG o PNG.');
    }

    const document: CreditDocument = {
      id: crypto.randomUUID(),
      type,
      originalFilename: file.name,
      mediaType: isPdf ? 'application/pdf' : isPng ? 'image/png' : 'image/jpeg',
      sizeBytes: file.size,
      uploadedBy: username,
      uploadedAt: new Date().toISOString(),
    };
    this.documentContents.set(`${id}:${document.id}`, file);
    this.creditDocumentsState.update((documents) => {
      const updated = new Map(documents);
      updated.set(id, [document, ...(updated.get(id) ?? [])]);
      return updated;
    });
    return document;
  }

  documentContent(id: number, documentId: string): Blob {
    this.findCredit(id);
    const content = this.documentContents.get(`${id}:${documentId}`);
    if (!content) {
      throw new Error('Documento no encontrado.');
    }
    return content;
  }

  addManualRisk(request: ManualRiskRequest): RiskEvaluation {
    const credit = this.findCredit(request.creditRequestId);
    const policy = this.policyState();
    // Igual que el backend: la evaluación manual registra decisión y motivo, sin puntaje ni nivel.
    const evaluation: RiskEvaluation = {
      id: this.nextRiskId++,
      creditRequestId: credit.id,
      score: null,
      manualReason: request.reason.trim(),
      result: request.result,
      riskLevel: null,
      policyId: policy?.id ?? null,
      policyMinScore: policy?.minScore ?? null,
      policyMaxAmountAutoApprove: policy?.maxAmountAutoApprove ?? null,
    };
    this.risksState.update((risks) => [evaluation, ...risks]);
    return evaluation;
  }

  currentPolicy(): Policy | null {
    return this.policyState();
  }

  saveCurrentPolicy(request: PolicyRequest, session: Session): Policy {
    if (session.role !== 'GERENTE_RIESGO') {
      throw new Error('Solo GERENTE_RIESGO puede modificar políticas.');
    }
    const changeReason = request.changeReason.trim();
    if (!changeReason) {
      throw new Error('El cambio de política requiere un motivo.');
    }
    if (!request.policyName.trim()) {
      throw new Error('El nombre de la política es obligatorio.');
    }
    if (request.lowRiskMinScore < request.mediumRiskMinScore) {
      throw new Error('El umbral bajo debe ser mayor o igual al umbral medio.');
    }
    if (request.mediumRiskMinScore < request.minScore) {
      throw new Error('El umbral medio debe ser mayor o igual al puntaje mínimo.');
    }
    request.approvalRules.forEach((rule) => {
      if (rule.maxAmount !== null && rule.maxAmount < rule.minAmount) {
        throw new Error('El monto máximo de una regla debe ser mayor o igual al mínimo.');
      }
    });
    const hasCatchAllRule = request.approvalRules.some(
      (rule) =>
        rule.active &&
        rule.minAmount === 0 &&
        rule.maxAmount === null &&
        rule.officeCode === null &&
        rule.officeRiskLevel === null &&
        rule.clientRiskLevel === null,
    );
    if (!hasCatchAllRule) {
      throw new Error('La política vigente requiere una regla general.');
    }

    const existing = this.policyState();
    const saved: Policy = {
      ...request,
      policyName: request.policyName.trim(),
      changeReason,
      id: existing?.id ?? this.nextPolicyId++,
      revision: (existing?.revision ?? 0) + 1,
      createdBy: existing?.createdBy ?? session.username,
      updatedBy: session.username,
      updatedAt: new Date().toISOString(),
      approvalRules: request.approvalRules.map((rule, index) => ({
        ...rule,
        id: existing?.approvalRules[index]?.id ?? this.nextRuleId++,
      })),
    };
    this.policyState.set(saved);
    this.auditPolicy(saved, existing ? 'UPDATED' : 'CREATED', session, changeReason);
    return saved;
  }

  saveProfile(request: OrganizationProfileRequest, session: Session): OrganizationProfile {
    if (session.role !== 'GERENTE_RIESGO' && session.role !== 'GERENTE_SUCURSAL') {
      throw new Error(
        'Solo GERENTE_RIESGO o GERENTE_SUCURSAL puede editar los datos de la entidad.',
      );
    }
    const legalName = request.legalName.trim();
    const nit = request.nit.trim();
    if (!legalName || !nit) {
      throw new Error('La razón social y el NIT de la entidad son obligatorios.');
    }
    const seenDays = new Set<number>();
    const schedules = request.schedules.map((schedule) => {
      if (seenDays.has(schedule.dayOfWeek)) {
        throw new Error('Cada día de la semana solo puede tener un horario.');
      }
      seenDays.add(schedule.dayOfWeek);
      if (schedule.active && schedule.closingTime <= schedule.openingTime) {
        throw new Error('La hora de cierre debe ser posterior a la de apertura.');
      }
      return { ...schedule };
    });
    const current = this.profileState();
    const saved: OrganizationProfile = {
      ...current,
      legalName,
      tradeName: request.tradeName?.trim() || null,
      nit,
      address: request.address.trim(),
      municipality: request.municipality.trim(),
      department: request.department.trim(),
      phone: request.phone?.trim() || null,
      email: request.email?.trim() || null,
      website: request.website?.trim() || null,
      updatedBy: session.username,
      updatedAt: new Date().toISOString(),
      schedules,
    };
    this.profileState.set(saved);
    return saved;
  }

  policyAudit(): PolicyAuditEvent[] {
    return [...this.policyAuditsState()].sort((left, right) =>
      left.createdAt.localeCompare(right.createdAt),
    );
  }

  private auditPolicy(
    policy: Policy,
    action: string,
    session: Session,
    reason: string | null,
  ): void {
    const event: PolicyAuditEvent = {
      id: this.policyAuditsState().length + 1,
      policyId: policy.id,
      action,
      actor: session.username,
      reason: reason?.trim() || null,
      createdAt: new Date().toISOString(),
    };
    this.policyAuditsState.update((events) => [...events, event]);
  }

  private evaluate(credit: Credit, segment: string): Credit {
    const policy = this.policyState();
    if (!policy) {
      throw new Error('No hay una política activa en los datos demo.');
    }
    const baseScore: Record<string, number> = {
      VIP: 90,
      PREMIUM: 80,
      STANDARD: 70,
    };
    let score = baseScore[segment.toUpperCase()] ?? 60;
    if (credit.requestedAmount > policy.maxAmountAutoApprove * 2) {
      score -= 25;
    } else if (credit.requestedAmount > policy.maxAmountAutoApprove) {
      score -= 15;
    } else if (credit.requestedAmount > policy.maxAmountAutoApprove * 0.75) {
      score -= 5;
    }
    if (credit.termMonths > 60) {
      score -= 15;
    } else if (credit.termMonths > 36) {
      score -= 5;
    }
    score = Math.max(0, Math.min(100, score));
    const riskLevel = this.riskLevel(score, policy);
    const result =
      score < policy.minScore
        ? 'REJECTED'
        : credit.requestedAmount <= policy.maxAmountAutoApprove
          ? 'APPROVED'
          : 'MANUAL_REVIEW';
    const matchingRule = policy.approvalRules
      .filter(
        (rule) =>
          rule.active &&
          credit.requestedAmount >= rule.minAmount &&
          (rule.maxAmount === null || credit.requestedAmount <= rule.maxAmount),
      )
      .sort((left, right) => right.priority - left.priority)[0];
    const evaluation: RiskEvaluation = {
      id: this.nextRiskId++,
      creditRequestId: credit.id,
      score,
      result,
      riskLevel,
      policyId: policy.id,
      policyMinScore: policy.minScore,
      policyMaxAmountAutoApprove: policy.maxAmountAutoApprove,
    };
    this.risksState.update((risks) => [evaluation, ...risks]);
    const rejected = result === 'REJECTED';
    const method = rejected
      ? null
      : (credit.amortizationMethod ?? policy.defaultAmortizationMethod);
    const rate = rejected ? null : annualRateForRisk(policy, riskLevel);
    const plan =
      method && rate !== null
        ? calculateFinancialPlan(credit.requestedAmount, credit.termMonths, rate, method)
        : null;
    const riskEvaluated: Credit = {
      ...credit,
      riskScore: score,
      riskResult: result,
      riskEvaluationId: evaluation.id,
      clientRiskLevel: riskLevel,
      requiredApprovalRole: matchingRule?.requiredRole ?? null,
      approvalOfficeScoped: matchingRule?.officeScoped ?? false,
      status: rejected ? 'REJECTED' : 'UNDER_RISK_REVIEW',
      amortizationMethod: method,
      annualInterestRate: rate,
      totalInterest: plan?.totalInterest ?? null,
      totalPayable: plan?.totalPayable ?? null,
      firstDueDate: plan?.firstDueDate ?? null,
      finalDueDate: plan?.finalDueDate ?? null,
      planFrozenAt: null,
      installments: plan?.installments ?? [],
      policyMinimumMonthlyIncome: rejected ? null : policy.minimumMonthlyIncome,
      policyMaxPaymentToIncomeRatio: rejected ? null : policy.maxPaymentToIncomeRatio,
      policyMaxDebtToIncomeRatio: rejected ? null : policy.maxDebtToIncomeRatio,
      policyRequireCodebtorBelowMinimumIncome:
        !rejected && policy.requireCodebtorBelowMinimumIncome,
    };
    const updated = rejected ? riskEvaluated : this.applyFinancialEvaluation(riskEvaluated);
    this.replaceCredit(updated);
    return updated;
  }

  private applyFinancialEvaluation(credit: Credit): Credit {
    if (credit.monthlyIncome === null || credit.monthlyIncome <= 0) {
      throw new Error('La solicitud no tiene ingreso mensual para evaluar capacidad de pago.');
    }
    const payment = Math.max(...credit.installments.map((installment) => installment.total));
    if (!Number.isFinite(payment)) {
      throw new Error('La solicitud no tiene plan de pagos para evaluar capacidad.');
    }
    const totalIncome = credit.monthlyIncome + (credit.coDebtor?.monthlyIncome ?? 0);
    const totalObligations =
      credit.otherMonthlyObligations + (credit.coDebtor?.otherMonthlyObligations ?? 0);
    const ratio = (value: number) => Math.round((value / totalIncome) * 10000) / 100;
    const rci = ratio(payment);
    const dti = ratio(payment + totalObligations);
    const belowMinimum =
      credit.policyRequireCodebtorBelowMinimumIncome &&
      credit.policyMinimumMonthlyIncome !== null &&
      totalIncome < credit.policyMinimumMonthlyIncome;
    const exceedsRci =
      credit.policyMaxPaymentToIncomeRatio !== null && rci > credit.policyMaxPaymentToIncomeRatio;
    const exceedsDti =
      credit.policyMaxDebtToIncomeRatio !== null && dti > credit.policyMaxDebtToIncomeRatio;
    const insufficient = belowMinimum || exceedsRci || exceedsDti;
    const base = {
      ...credit,
      monthlyPayment: payment,
      paymentToIncomeRatio: rci,
      debtToIncomeRatio: dti,
    };

    if (insufficient && !credit.coDebtor) {
      return {
        ...base,
        status: 'PENDING_CO_DEBTOR',
        financialDecision: 'CO_DEBTOR_REQUIRED',
        financialEvaluationReason: `Capacidad de pago insuficiente con el solicitante; se requiere codeudor (RCI ${rci}%, DTI ${dti}%).`,
        complianceRequired: false,
        complianceStatus: 'NOT_REQUIRED',
      };
    }
    if (insufficient) {
      return {
        ...base,
        status: 'REJECTED',
        financialDecision: 'FAILED',
        financialEvaluationReason: `Capacidad de pago insuficiente incluso con codeudor (RCI ${rci}%, DTI ${dti}%).`,
        complianceRequired: false,
        complianceStatus: 'NOT_REQUIRED',
      };
    }

    const requiresCompliance =
      credit.applicantPep ||
      credit.applicantForeignTaxResident ||
      (credit.coDebtor?.pep ?? false) ||
      (credit.coDebtor?.foreignTaxResident ?? false);
    return {
      ...base,
      status: requiresCompliance ? 'UNDER_COMPLIANCE_REVIEW' : 'UNDER_RISK_REVIEW',
      financialDecision: 'PASS',
      financialEvaluationReason: `Capacidad de pago viable${credit.coDebtor ? ' con codeudor' : ''} (RCI ${rci}%, DTI ${dti}%).`,
      complianceRequired: requiresCompliance,
      complianceStatus: requiresCompliance ? 'PENDING' : 'NOT_REQUIRED',
      complianceReviewedBy: null,
      complianceReviewedAt: null,
      complianceNotes: null,
    };
  }

  private toCoDebtor(request: CoDebtorRequest): CoDebtor {
    return {
      fullName: request.fullName.trim(),
      documentNumber: request.documentNumber.trim(),
      monthlyIncome: request.monthlyIncome,
      otherMonthlyObligations: request.otherMonthlyObligations,
      incomeProofReference: request.incomeProofReference.trim(),
      consent: request.consent,
      pep: request.pep,
      foreignTaxResident: request.foreignTaxResident,
    };
  }

  private riskLevel(score: number, policy: Policy | null | undefined): RiskLevel {
    const low = policy?.lowRiskMinScore ?? 80;
    const medium = policy?.mediumRiskMinScore ?? 60;
    if (score >= low) {
      return 'LOW';
    }
    return score >= medium ? 'MEDIUM' : 'HIGH';
  }

  private findCredit(id: number): Credit {
    const credit = this.creditsState().find((item) => item.id === id);
    if (!credit) {
      throw new Error('La solicitud demo no existe.');
    }
    return credit;
  }

  private findClient(id: number): Client {
    const client = this.clientsState().find((item) => item.id === id);
    if (!client) {
      throw new Error('El cliente demo no existe.');
    }
    return client;
  }

  private findEmployee(id: number): Employee {
    const employee = this.employeesState().find((item) => item.id === id);
    if (!employee) {
      throw new Error('El empleado demo no existe.');
    }
    return employee;
  }

  private replaceClient(updated: Client): void {
    this.clientsState.update((clients) =>
      clients.map((client) => (client.id === updated.id ? updated : client)),
    );
  }

  private replaceEmployee(updated: Employee): void {
    this.employeesState.update((employees) =>
      employees.map((employee) => (employee.id === updated.id ? updated : employee)),
    );
  }

  private requireEmployeeManager(session: Session): void {
    if (session.role !== 'ADMINISTRADOR_RRHH') {
      throw new Error('Solo ADMINISTRADOR_RRHH puede administrar empleados.');
    }
  }

  private validateAssignableEmployeeRole(role: Role): void {
    if (role === 'GERENTE_RIESGO' || role === 'ADMINISTRADOR_RRHH') {
      throw new Error('Ese rol debe asignarse por un proceso privilegiado.');
    }
  }

  private replaceCredit(updated: Credit): void {
    this.creditsState.update((credits) =>
      credits.map((credit) => (credit.id === updated.id ? updated : credit)),
    );
  }
}

export type DemoRole = Role;
