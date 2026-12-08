import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { criarEtagInterceptor } from './etag.interceptor';

describe('etagInterceptor', () => {
  let http: HttpClient;
  let servidor: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([criarEtagInterceptor()])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    servidor = TestBed.inject(HttpTestingController);
  });

  afterEach(() => servidor.verify());

  it('reenvia a ETag e, com 304, entrega o mesmo corpo de antes', async () => {
    const primeira = firstValueFrom(http.get('/api/v1/veiculos/status'));
    const req1 = servidor.expectOne('/api/v1/veiculos/status');
    expect(req1.request.headers.has('If-None-Match')).toBe(false);
    req1.flush({ total: 3 }, { headers: { ETag: '"abc"' } });
    const corpo = await primeira;

    const segunda = firstValueFrom(http.get('/api/v1/veiculos/status'));
    const req2 = servidor.expectOne('/api/v1/veiculos/status');
    expect(req2.request.headers.get('If-None-Match')).toBe('"abc"');
    req2.flush(null, { status: 304, statusText: 'Not Modified' });
    expect(await segunda).toBe(corpo);
  });

  it('não mexe em escrita, no tempo real nem no login', async () => {
    const escrita = firstValueFrom(http.post('/api/v1/alertas/1/verificar', {}));
    servidor.expectOne('/api/v1/alertas/1/verificar').flush({}, { headers: { ETag: '"x"' } });
    await escrita;
    const me = firstValueFrom(http.get('/api/v1/auth/me'));
    servidor.expectOne('/api/v1/auth/me').flush({}, { headers: { ETag: '"y"' } });
    await me;
    const deNovo = firstValueFrom(http.get('/api/v1/auth/me'));
    const req = servidor.expectOne('/api/v1/auth/me');
    expect(req.request.headers.has('If-None-Match')).toBe(false);
    req.flush({});
    await deNovo;
  });

  it('erro de verdade continua sendo erro', async () => {
    const pedido = firstValueFrom(http.get('/api/v1/dashboard/resumo'));
    servidor.expectOne('/api/v1/dashboard/resumo').flush(null, { status: 500, statusText: 'Erro' });
    await expect(pedido).rejects.toMatchObject({ status: 500 });
  });
});
