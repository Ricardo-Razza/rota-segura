import { vi } from 'vitest';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { carga, cargaPorChave } from './carga';

describe('cargaPorChave', () => {
  function montar() {
    const chave = signal<number | null>(1);
    const pedidos = new Map<number, Subject<string[]>>();
    const consulta = TestBed.runInInjectionContext(() =>
      cargaPorChave(
        () => chave(),
        (k) => {
          const resposta = new Subject<string[]>();
          pedidos.set(k, resposta);
          return resposta;
        },
        { vazio: (d) => d.length === 0 },
      ),
    );
    TestBed.tick();
    return { chave, pedidos, consulta };
  }

  it('entrega o dado da chave pedida, com os estados do card', () => {
    const { pedidos, consulta } = montar();
    expect(consulta.estado()).toBe('carregando');
    pedidos.get(1)!.next(['um']);
    expect(consulta.dados()).toEqual(['um']);
    expect(consulta.estado()).toBe('ok');
  });

  it('ao mudar a chave, o dado anterior some enquanto o novo carrega', () => {
    const { chave, pedidos, consulta } = montar();
    pedidos.get(1)!.next(['um']);
    chave.set(2);
    TestBed.tick();
    expect(consulta.dados()).toBeNull();
    expect(consulta.estado()).toBe('carregando');
    pedidos.get(2)!.next([]);
    expect(consulta.estado()).toBe('vazio');
  });

  it('se a busca da nova chave falhar, é erro, e não o dado antigo desatualizado', () => {
    const { chave, pedidos, consulta } = montar();
    pedidos.get(1)!.next(['um']);
    chave.set(2);
    TestBed.tick();
    pedidos.get(2)!.error(new Error('falhou'));
    expect(consulta.dados()).toBeNull();
    expect(consulta.estado()).toBe('erro');
  });

  it('falha ao recarregar a mesma chave mantém o dado, marcado como desatualizado', () => {
    const { pedidos, consulta } = montar();
    pedidos.get(1)!.next(['um']);
    consulta.recarregar(true);
    TestBed.tick();
    pedidos.get(1)!.error(new Error('falhou'));
    expect(consulta.dados()).toEqual(['um']);
    expect(consulta.estado()).toBe('desatualizado');
  });

  it('sem chave não busca nada', () => {
    const { chave, consulta } = montar();
    chave.set(null);
    TestBed.tick();
    expect(consulta.dados()).toBeNull();
    expect(consulta.carregando()).toBe(false);
  });
});

describe('carga em recargas ao vivo', () => {
  function montar() {
    const pedidos: Subject<{ n: number }>[] = [];
    const consulta = TestBed.runInInjectionContext(() =>
      carga(() => {
        const resposta = new Subject<{ n: number }>();
        pedidos.push(resposta);
        return resposta;
      }),
    );
    TestBed.tick();
    return { pedidos, consulta };
  }

  function responder(pedido: Subject<{ n: number }>, valor: { n: number }) {
    pedido.next(valor);
    pedido.complete();
  }

  it('resposta igual à anterior não troca o dado (a tela não redesenha)', () => {
    const { pedidos, consulta } = montar();
    responder(pedidos[0], { n: 1 });
    const primeiro = consulta.dados();
    consulta.recarregar(true);
    TestBed.tick();
    responder(pedidos[1], { n: 1 });
    expect(consulta.dados()).toBe(primeiro);
    consulta.recarregar(true);
    TestBed.tick();
    responder(pedidos[2], { n: 2 });
    expect(consulta.dados()).toEqual({ n: 2 });
  });

  it('rajada de eventos com busca em andamento vira uma única busca depois dela', () => {
    const { pedidos, consulta } = montar();
    consulta.recarregar(true);
    consulta.recarregar(true);
    consulta.recarregar(true);
    TestBed.tick();
    expect(pedidos.length).toBe(1);
    responder(pedidos[0], { n: 1 });
    TestBed.tick();
    expect(pedidos.length).toBe(2);
    responder(pedidos[1], { n: 1 });
    TestBed.tick();
    expect(pedidos.length).toBe(2);
  });

  it('com a aba escondida, guarda a recarga para quando ela voltar', () => {
    const { pedidos, consulta } = montar();
    responder(pedidos[0], { n: 1 });
    const oculto = vi.spyOn(document, 'hidden', 'get').mockReturnValue(true);
    consulta.recarregar(true);
    consulta.recarregar(true);
    TestBed.tick();
    expect(pedidos.length).toBe(1);
    oculto.mockReturnValue(false);
    document.dispatchEvent(new Event('visibilitychange'));
    TestBed.tick();
    expect(pedidos.length).toBe(2);
    oculto.mockRestore();
  });
});
