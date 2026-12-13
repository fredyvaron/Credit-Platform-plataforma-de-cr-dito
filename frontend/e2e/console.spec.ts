import { readFile } from 'node:fs/promises';
import { Page, expect, test } from '@playwright/test';

type MonitoredWindow = Window & { __cspViolations?: string[] };

async function monitorPage(page: Page): Promise<() => Promise<void>> {
  const errors: string[] = [];
  page.on('pageerror', (error) => errors.push(`pageerror: ${error.message}`));
  page.on('console', (message) => {
    if (message.type() === 'error') {
      errors.push(`console: ${message.text()}`);
    }
  });

  await page.addInitScript(() => {
    const target = window as MonitoredWindow;
    target.__cspViolations = [];
    document.addEventListener('securitypolicyviolation', (event) => {
      target.__cspViolations?.push(
        `${event.effectiveDirective} bloqueó ${event.blockedURI || 'inline'}`,
      );
    });
  });

  return async () => {
    await page.evaluate(
      () => new Promise<void>((resolve) => requestAnimationFrame(() => resolve())),
    );
    const violations = await page.evaluate(() => (window as MonitoredWindow).__cspViolations ?? []);
    expect(errors, `Errores de navegador:\n${errors.join('\n')}`).toEqual([]);
    expect(violations, `Violaciones CSP:\n${violations.join('\n')}`).toEqual([]);
  };
}

async function enterDemo(page: Page, returnUrl = '/credits', roleLabel?: string): Promise<void> {
  await page.goto(`/login?returnUrl=${encodeURIComponent(returnUrl)}`);
  await expect(page.getByRole('heading', { name: 'Iniciar sesión' })).toBeVisible();

  if (roleLabel) {
    await page.getByLabel('Rol para la demostración').click();
    await page.getByRole('option', { name: roleLabel, exact: true }).click();
  }

  await page.getByRole('button', { name: 'Entrar en modo demostración' }).click();
}

test('demo login carga solicitudes sin errores CSP', async ({ page }) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page);

  await expect(page).toHaveURL(/\/credits$/);
  await expect(page.getByRole('heading', { name: 'Solicitudes de crédito' })).toBeVisible();
  await expect(page.getByRole('status').filter({ hasText: 'Modo demostración' })).toBeVisible();
  await expect(page.getByText('María Fernanda López').first()).toBeVisible();
  await expect(page.getByRole('link', { name: 'Políticas', exact: true })).toHaveCount(0);
  await page.reload();
  await expect(page.getByRole('heading', { name: 'Solicitudes de crédito' })).toBeVisible();
  await expect(page.getByText('demo.asesor_comercial').first()).toBeVisible();
  await assertClean();
});

test('GERENTE_RIESGO edita la política vigente en sitio en demo', async ({ page }) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page, '/policies', 'Gerente de riesgo');

  await expect(page).toHaveURL(/\/policies$/);
  await expect(page.getByRole('heading', { name: 'Política de riesgo' })).toBeVisible();
  await expect(
    page.getByRole('heading', { name: 'Política general de crédito 2026' }),
  ).toBeVisible();
  await expect(page.getByRole('link', { name: 'Ver historial' })).toBeVisible();
  await page.getByRole('link', { name: 'Editar política' }).click();
  await expect(page.getByRole('heading', { name: 'Editar política vigente' })).toBeVisible();

  await page.getByLabel('Nombre de la política').fill('Política actualizada E2E');
  await page.getByLabel('Motivo del cambio').fill('Ajuste de nombre validado en E2E');
  await page.getByRole('button', { name: 'Guardar cambios' }).click();

  await expect(page).toHaveURL(/\/policies$/);
  await expect(page.getByRole('heading', { name: 'Política actualizada E2E' })).toBeVisible();
  await expect(page.getByText('Vigente', { exact: true }).first()).toBeVisible();
  await expect(page.getByRole('link', { name: 'Editar política' })).toBeVisible();
  await assertClean();
});

test('ASESOR_COMERCIAL no puede abrir políticas', async ({ page }) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page, '/policies');

  await expect(page).toHaveURL(/\/forbidden$/);
  await expect(page.getByRole('heading', { name: 'Acceso denegado' })).toBeVisible();
  await page.getByRole('link', { name: 'Volver al inicio' }).click();
  await expect(page).toHaveURL(/\/credits$/);
  await assertClean();
});

test('ADMINISTRADOR_RRHH no ve solicitudes ni clientes', async ({ page }) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page, '/credits', 'Administrador de recursos humanos');

  await expect(page).toHaveURL(/\/forbidden$/);
  await expect(page.getByRole('link', { name: 'Solicitudes' })).toHaveCount(0);
  await expect(page.getByRole('link', { name: 'Clientes' })).toHaveCount(0);
  await page.getByRole('link', { name: 'Volver al inicio' }).click();
  await expect(page).toHaveURL(/\/employees$/);
  await assertClean();
});

test('genera y descarga el comprobante de aprobación como PDF válido', async ({ page }) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page);

  await page.getByRole('link', { name: 'Ver solicitud 2' }).click();
  await expect(page.getByRole('heading', { name: 'Solicitud #2' })).toBeVisible();

  const downloadPromise = page.waitForEvent('download');
  await page.getByRole('button', { name: 'Comprobante de aprobación' }).click();
  const download = await downloadPromise;

  expect(download.suggestedFilename()).toBe('comprobante-aprobacion-2.pdf');
  const filePath = await download.path();
  expect(filePath).not.toBeNull();
  const firstBytes = (await readFile(filePath!, 'utf8')).slice(0, 5);
  expect(firstBytes).toBe('%PDF-');
  await assertClean();
});

test('genera el comprobante separado de desembolso', async ({ page }) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page);

  await page.getByRole('link', { name: 'Ver solicitud 3' }).click();
  await expect(page.getByRole('heading', { name: 'Solicitud #3' })).toBeVisible();
  const downloadPromise = page.waitForEvent('download');
  await page.getByRole('button', { name: 'Comprobante de desembolso' }).click();
  const download = await downloadPromise;

  expect(download.suggestedFilename()).toBe('comprobante-desembolso-3.pdf');
  const filePath = await download.path();
  expect(filePath).not.toBeNull();
  expect((await readFile(filePath!, 'utf8')).slice(0, 5)).toBe('%PDF-');
  await assertClean();
});

test('carga y descarga soportes de ingreso en modo demo', async ({ page }) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page);

  await page.getByRole('link', { name: 'Ver solicitud 2' }).click();
  await page.getByLabel('Archivo').setInputFiles({
    name: 'ingresos-e2e.pdf',
    mimeType: 'application/pdf',
    buffer: Buffer.from('%PDF-1.7\ncontenido de prueba'),
  });
  await page.getByRole('button', { name: 'Cargar soporte' }).click();
  await expect(page.getByText('ingresos-e2e.pdf')).toBeVisible();

  const downloadPromise = page.waitForEvent('download');
  await page.getByRole('button', { name: 'Descargar' }).click();
  const download = await downloadPromise;
  expect(download.suggestedFilename()).toBe('ingresos-e2e.pdf');
  await assertClean();
});

test('la navegación móvil no presenta desbordamiento horizontal', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  const assertClean = await monitorPage(page);
  await enterDemo(page);

  await expect(page.locator('.mobile-list .mobile-card').first()).toBeVisible();
  await expect(page.locator('.desktop-table')).toBeHidden();

  const detailLink = page.getByRole('link', { name: 'Ver detalle' }).first();
  const detailId = (await detailLink.getAttribute('href'))?.split('/').pop() ?? '';
  await detailLink.click();
  await expect(page.getByRole('heading', { name: `Solicitud #${detailId}` })).toBeVisible();
  await expect(
    page.getByRole('heading', { name: 'Capacidad de pago y cumplimiento' }),
  ).toBeVisible();
  const detailOverflow = await page.evaluate(
    () => document.documentElement.scrollWidth - window.innerWidth,
  );
  expect(detailOverflow).toBeLessThanOrEqual(1);

  await page.getByRole('button', { name: 'Menú' }).click();
  await page.getByRole('link', { name: 'Clientes' }).click();
  await expect(page.getByRole('heading', { name: 'Clientes' })).toBeVisible();

  const overflow = await page.evaluate(
    () => document.documentElement.scrollWidth - window.innerWidth,
  );
  expect(overflow).toBeLessThanOrEqual(1);
  await assertClean();
});

test('ASESOR_COMERCIAL crea un cliente y una solicitud evaluada', async ({ page }) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page);

  await page.getByRole('link', { name: 'Clientes' }).click();
  await expect(page.getByRole('heading', { name: 'Clientes' })).toBeVisible();
  await page.getByRole('button', { name: 'Nuevo cliente' }).click();

  const dialog = page.getByRole('dialog');
  await expect(dialog.getByRole('heading', { name: 'Nuevo cliente' })).toBeVisible();
  await dialog.getByLabel('Número de documento').fill('999000111');
  await dialog.getByLabel('Nombre completo').fill('Cliente E2E');
  await dialog.getByLabel('Fecha de nacimiento').fill('1990-05-15');
  await dialog.getByLabel('Correo electrónico').fill('cliente.e2e@example.test');
  await dialog.getByLabel('Teléfono').fill('3000000000');
  await expect(dialog.getByLabel('Segmento inicial')).toHaveValue('STANDARD');
  await dialog.getByRole('combobox', { name: 'Oficina' }).click();
  await page.getByRole('option', { name: /BOG-01/ }).click();
  await dialog.getByRole('button', { name: 'Crear cliente' }).click();

  await expect(dialog).toBeHidden();
  await expect(
    page.locator('.desktop-table').getByText('Cliente E2E', { exact: true }),
  ).toBeVisible();

  await page.getByRole('link', { name: 'Solicitudes' }).click();
  await page.getByRole('link', { name: 'Nueva solicitud' }).click();
  await expect(page.getByRole('heading', { name: 'Nueva solicitud' })).toBeVisible();

  await page.getByRole('combobox', { name: 'Cliente' }).click();
  await page.getByRole('option', { name: /Cliente E2E/ }).click();
  await page.getByLabel('Monto solicitado').fill('1000000');
  await page.getByLabel('Plazo en meses').fill('12');
  await page.getByLabel('Ingreso mensual del solicitante').fill('4000000');
  await page.getByLabel('Otras obligaciones mensuales').fill('0');
  await page.getByLabel('Referencia del soporte de ingresos').fill('e2e/soporte-ingreso.pdf');
  await page.getByRole('button', { name: 'Crear y evaluar' }).click();

  await expect(page).toHaveURL(/\/credits\/100$/);
  await expect(page.getByRole('heading', { name: 'Solicitud #100' })).toBeVisible();
  await expect(page.getByText('Cliente E2E').first()).toBeVisible();
  await expect(page.getByText('Capacidad viable').first()).toBeVisible();
  await assertClean();
});

test('GERENTE_RIESGO clasifica clientes con opciones controladas y motivo auditado', async ({
  page,
}) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page, '/clients', 'Gerente de riesgo');
  await page.getByRole('link', { name: 'Ver cliente María Fernanda López' }).click();

  await page.getByRole('combobox', { name: 'Nuevo segmento' }).click();
  await page.getByRole('option', { name: 'VIP', exact: true }).click();
  await page.getByLabel('Motivo del cambio').fill('Clasificación validada por riesgo');
  await page.getByRole('button', { name: 'Guardar segmento' }).click();

  await expect(page.getByText('Historial de segmento')).toBeVisible();
  await expect(page.getByText(/STANDARD → VIP/)).toBeVisible();
  await expect(page.getByText('Clasificación validada por riesgo')).toBeVisible();
  await assertClean();
});

test('ASESOR_COMERCIAL edita contacto sin cambiar la clasificación del cliente', async ({
  page,
}) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page, '/clients');
  await page.getByRole('link', { name: 'Ver cliente María Fernanda López' }).click();

  await page.getByRole('button', { name: 'Editar contacto' }).click();
  await page.getByLabel('Correo electrónico').fill('maria.actualizada@example.test');
  await page.getByLabel('Teléfono').fill('3005551999');
  await page.getByRole('button', { name: 'Guardar contacto' }).click();

  await expect(page.getByText('maria.actualizada@example.test')).toBeVisible();
  await expect(page.getByText('3005551999')).toBeVisible();
  await expect(page.getByText('STANDARD', { exact: true })).toBeVisible();
  await expect(page.getByRole('combobox', { name: 'Nuevo segmento' })).toHaveCount(0);
  await assertClean();
});

test('ADMINISTRADOR_RRHH crea, edita y da de baja empleados', async ({ page }) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page, '/employees', 'Administrador de recursos humanos');
  await page.getByRole('button', { name: 'Nuevo empleado' }).click();

  const dialog = page.getByRole('dialog');
  await dialog.getByLabel('Número de documento').fill('EMP-E2E-001');
  await dialog.getByLabel('Nombre completo').fill('Empleado E2E');
  await dialog.getByRole('combobox', { name: 'Rol' }).click();
  await page.getByRole('option', { name: 'Cajero', exact: true }).click();
  await dialog.getByLabel('Sucursal').fill('Sucursal de prueba');
  await dialog.getByRole('combobox', { name: 'Oficina' }).click();
  await page.getByRole('option', { name: /BOG-01/ }).click();
  await dialog.getByRole('button', { name: 'Guardar' }).click();

  const row = page.locator('tr').filter({ hasText: 'EMP-E2E-001' });
  await expect(row).toContainText('Empleado E2E');
  await row.getByRole('button', { name: 'Editar' }).click();
  const editDialog = page.getByRole('dialog');
  await editDialog.getByLabel('Nombre completo').fill('Empleado E2E Actualizado');
  await editDialog.getByRole('button', { name: 'Guardar' }).click();
  await expect(row).toContainText('Empleado E2E Actualizado');

  page.once('dialog', (confirmation) => confirmation.accept());
  await row.getByRole('button', { name: 'Dar de baja' }).click();
  await expect(row).toContainText('Dado de baja');
  await assertClean();
});

test('ASESOR_COMERCIAL registra un codeudor cuando la capacidad de pago no alcanza', async ({
  page,
}) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page, '/credits/new');

  await page.getByRole('combobox', { name: 'Cliente' }).click();
  await page.getByRole('option', { name: /María Fernanda López/ }).click();
  await page.getByLabel('Monto solicitado').fill('8500000');
  await page.getByLabel('Plazo en meses').fill('36');
  await page.getByLabel('Ingreso mensual del solicitante').fill('1200000');
  await page.getByLabel('Otras obligaciones mensuales').fill('0');
  await page.getByLabel('Referencia del soporte de ingresos').fill('e2e/ingreso-bajo.pdf');
  await page.getByRole('button', { name: 'Crear y evaluar' }).click();

  await expect(page.locator('.header-meta .status')).toHaveText('Pendiente de codeudor');
  await page.getByRole('button', { name: 'Registrar codeudor' }).click();

  const dialog = page.getByRole('dialog');
  await expect(dialog.getByRole('heading', { name: 'Registrar codeudor' })).toBeVisible();
  await dialog.getByLabel('Nombre completo del codeudor').fill('Codeudor E2E');
  await dialog.getByLabel('Documento del codeudor').fill('901234567');
  await dialog.getByLabel('Ingreso mensual del codeudor').fill('3000000');
  await dialog.getByLabel('Otras obligaciones mensuales').fill('0');
  await dialog.getByLabel('Soporte de ingresos del codeudor').fill('e2e/codeudor-ingresos.pdf');
  await dialog.getByRole('checkbox', { name: /autoriza expresamente/i }).check();
  await dialog.getByRole('button', { name: 'Registrar codeudor' }).click();

  await expect(dialog).toBeHidden();
  await expect(page.locator('.header-meta .status')).toHaveText('En revisión de riesgo');
  await expect(page.getByText('Codeudor E2E').first()).toBeVisible();
  await assertClean();
});

test('OFICIAL_CUMPLIMIENTO emite el dictamen de una solicitud con condición PEP', async ({
  page,
}) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page, '/credits/new');

  await page.getByRole('combobox', { name: 'Cliente' }).click();
  await page.getByRole('option', { name: /María Fernanda López/ }).click();
  await page.getByLabel('Monto solicitado').fill('8500000');
  await page.getByLabel('Plazo en meses').fill('36');
  await page.getByLabel('Ingreso mensual del solicitante').fill('4000000');
  await page.getByLabel('Otras obligaciones mensuales').fill('0');
  await page.getByLabel('Referencia del soporte de ingresos').fill('e2e/ingreso-pep.pdf');
  await page.getByRole('checkbox', { name: /persona expuesta políticamente/i }).check();
  await page.getByRole('button', { name: 'Crear y evaluar' }).click();

  await expect(page.locator('.header-meta .status')).toHaveText('En revisión de cumplimiento');
  const creditId = new URL(page.url()).pathname.split('/').pop();

  await page.getByRole('button', { name: 'Salir' }).click();
  await expect(page.getByRole('heading', { name: 'Iniciar sesión' })).toBeVisible();
  await page.getByLabel('Rol para la demostración').click();
  await page.getByRole('option', { name: 'Oficial de cumplimiento', exact: true }).click();
  await page.getByRole('button', { name: 'Entrar en modo demostración' }).click();
  await expect(page.getByRole('heading', { name: 'Solicitudes de crédito' })).toBeVisible();
  await page.getByRole('link', { name: `Ver solicitud ${creditId}`, exact: true }).click();
  await expect(page.getByRole('heading', { name: `Solicitud #${creditId}` })).toBeVisible();

  await page.getByRole('button', { name: 'Dictamen de cumplimiento' }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByRole('heading', { name: 'Dictamen de cumplimiento' })).toBeVisible();
  await dialog.getByRole('radio', { name: 'Aprobar cumplimiento' }).check();
  await dialog.getByLabel('Observaciones del dictamen').fill('Revisión sin hallazgos');
  await dialog.getByRole('button', { name: 'Registrar dictamen' }).click();

  await expect(dialog).toBeHidden();
  await expect(page.locator('.header-meta .status')).toHaveText('En revisión de riesgo');
  await expect(page.getByText('Aprobada por cumplimiento').first()).toBeVisible();
  await assertClean();
});

test('ANALISTA_RIESGOS registra una evaluación manual en demo', async ({ page }) => {
  const assertClean = await monitorPage(page);
  await enterDemo(page, '/risks/new', 'Analista de riesgos');

  await expect(page.getByRole('heading', { name: 'Evaluación manual de riesgo' })).toBeVisible();
  await page.getByRole('combobox', { name: 'Solicitud' }).click();
  await page.getByRole('option', { name: /#4/ }).click();
  await page.getByLabel('Motivo de la decisión').fill('Soportes de ingreso revisados por el analista');
  await page.getByRole('button', { name: 'Registrar evaluación' }).click();

  await expect(page).toHaveURL(/\/risks$/);
  await expect(page.getByRole('heading', { name: 'Evaluaciones de riesgo' })).toBeVisible();
  await expect(page.locator('.desktop-table').getByText('Soportes de ingreso revisados por el analista')).toBeVisible();
  await assertClean();
});
