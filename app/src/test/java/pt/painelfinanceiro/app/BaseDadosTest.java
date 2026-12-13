package pt.painelfinanceiro.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

import pt.painelfinanceiro.app.data.PainelDbHelper;
import pt.painelfinanceiro.app.data.PainelRepository;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.DadosJson;
import pt.painelfinanceiro.app.domain.Operacoes;
import pt.painelfinanceiro.app.domain.RegraException;
import pt.painelfinanceiro.app.domain.Tempo;

/** A base de dados SQLite (SQLiteOpenHelper) e o repositório, com SQLite a sério na JVM. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BaseDadosTest {
    private final Context ctx = ApplicationProvider.getApplicationContext();

    /** Deixa o trabalho em segundo plano acabar e entrega os resultados ao thread principal. */
    private static void sincronizar(PainelRepository repo) throws Exception {
        for (int i = 0; i < 2; i++) {
            repo.io().submit(() -> { }).get();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }

    @Test
    public void guardarELerDevolveOsMesmosDados() {
        Dados exemplo = Operacoes.exemploFicticio(LocalDate.now(), Tempo.agora());
        PainelDbHelper db = new PainelDbHelper(ctx, "ida-e-volta.db", PainelDbHelper.DB_VERSION);

        db.substituirTudo(exemplo);
        Dados lidos = db.lerTudo();

        assertEquals(DadosJson.paraJson(exemplo), DadosJson.paraJson(lidos));
        assertEquals(exemplo.meses.size(), lidos.meses.size());
        assertEquals(exemplo.registos.size(), lidos.registos.size());
        db.close();
    }

    @Test
    public void substituirApagaOQueJaLaEstava() {
        PainelDbHelper db = new PainelDbHelper(ctx, "substituir.db", PainelDbHelper.DB_VERSION);
        db.substituirTudo(Operacoes.exemploFicticio(LocalDate.now(), Tempo.agora()));

        db.substituirTudo(Dados.vazios(Tempo.agora()));
        Dados d = db.lerTudo();

        assertTrue(d.meses.isEmpty());
        assertTrue(d.registos.isEmpty());
        assertTrue(d.valores.isEmpty());
        db.close();
    }

    @Test
    public void baseDeDadosVazia_devolveDadosVazios() {
        PainelDbHelper db = new PainelDbHelper(ctx, "vazia.db", PainelDbHelper.DB_VERSION);
        Dados d = db.lerTudo();
        assertNotNull(d.definicoes);
        assertEquals("23-30", d.definicoes.faseIdade());
        assertTrue(d.registos.isEmpty());
        db.close();
    }

    /** onUpgrade: uma base de dados da versão 1 passa à atual sem perder registos. */
    @Test
    public void atualizarDaVersao1ParaAAtualMantemOsRegistos() {
        SQLiteOpenHelper v1 = new SQLiteOpenHelper(ctx, "antiga.db", null, 1) {
            @Override
            public void onCreate(SQLiteDatabase db) {
                PainelDbHelper.criarTabelasV1(db);
            }

            @Override
            public void onUpgrade(SQLiteDatabase db, int a, int b) {
            }
        };
        SQLiteDatabase antiga = v1.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("data", "2025-12-31");
        cv.put("tipo", "31dez");
        cv.put("etfs", 5000.0);
        cv.put("acoes", 1000.0);
        cv.put("terras", 500.0);
        cv.put("cripto", 100.0);
        cv.put("aportes", 0.0);
        cv.put("levantamentos", 0.0);
        antiga.insertOrThrow("registos", null, cv);
        v1.close();

        PainelDbHelper nova = new PainelDbHelper(ctx, "antiga.db", PainelDbHelper.DB_VERSION);
        Dados d = nova.lerTudo();

        assertEquals(1, d.registos.size());
        assertEquals(5000.0, d.registos.get(0).etfs(), 0);
        assertNull(d.registos.get(0).investido()); // coluna nova, ainda sem valor
        assertTrue(d.registos.get(0).outros().isEmpty()); // coluna da versão 3, ainda sem valor
        assertEquals(PainelDbHelper.DB_VERSION, nova.getReadableDatabase().getVersion());
        nova.close();
    }

    /** onUpgrade: da versão 2 para a atual acrescentam-se as colunas novas sem perder meses nem registos. */
    @Test
    public void atualizarDaVersao2ParaAAtualAcrescentaColunasSemPerderDados() {
        SQLiteOpenHelper v2 = new SQLiteOpenHelper(ctx, "versao2.db", null, 2) {
            @Override
            public void onCreate(SQLiteDatabase db) {
                PainelDbHelper.criarTabelasV1(db);
                db.execSQL("ALTER TABLE registos ADD COLUMN investido REAL");
            }

            @Override
            public void onUpgrade(SQLiteDatabase db, int a, int b) {
            }
        };
        SQLiteDatabase antiga = v2.getWritableDatabase();
        ContentValues mes = new ContentValues();
        mes.put("chave", "2026-10");
        mes.put("receita", 1500.0);
        mes.put("investido", 375.0);
        mes.put("aportesJson", "{\"etfs\":307.1,\"acoes\":67.9}");
        mes.put("somado", 1);
        antiga.insertOrThrow("meses", null, mes);
        v2.close();

        PainelDbHelper nova = new PainelDbHelper(ctx, "versao2.db", PainelDbHelper.DB_VERSION);
        Dados d = nova.lerTudo();

        Dados.Mes m = d.meses.get("2026-10");
        assertNull(m.previsto()); // coluna nova, ainda sem valor
        assertTrue(m.jaInvestido()); // sem plano guardado, o mês conta como investido por inteiro
        assertEquals(67.9, m.aportes().get("acoes"), 0);
        assertEquals(PainelDbHelper.DB_VERSION, nova.getReadableDatabase().getVersion());
        nova.close();
    }

    /** Um mês só em parte investido e um registo com tipos além dos quatro de base voltam iguais da base de dados. */
    @Test
    public void guardaOPlanoFixadoEOsOutrosTiposDosRegistos() {
        String agora = Tempo.agora();
        Dados d = Operacoes.exemploFicticio(LocalDate.of(2026, 10, 25), agora);
        d = Operacoes.definirInvestidos(d, "2026-10", 1500, java.util.Set.of("etfs"), true, agora);
        java.util.Map<String, Double> valores = new java.util.LinkedHashMap<>(d.valores);
        valores.put("renda_fixa", 250.0);
        d = Operacoes.gerarRegisto(d, "2026-12-31", "31dez", 8000.0, valores, null, null, agora);
        PainelDbHelper db = new PainelDbHelper(ctx, "parcial.db", PainelDbHelper.DB_VERSION);

        db.substituirTudo(d);
        Dados lidos = db.lerTudo();

        assertTrue(lidos.meses.get("2026-10").parcial());
        assertEquals(d.meses.get("2026-10").previsto(), lidos.meses.get("2026-10").previsto());
        Dados.Registo r = lidos.registos.get(lidos.registos.size() - 1);
        assertEquals(250.0, r.outros().get("renda_fixa"), 0);
        assertEquals(DadosJson.paraJson(d), DadosJson.paraJson(lidos));
        db.close();
    }

    @Test
    public void repositorioGravaELeEmSegundoPlano() throws Exception {
        PainelRepository repo = new PainelRepository(ctx);
        AtomicReference<Dados> recebido = new AtomicReference<>();
        AtomicReference<String> erro = new AtomicReference<>();

        repo.executar(d -> Operacoes.guardarReceita(d, "2026-11", 1500, Tempo.agora()), (dados, e) -> {
            recebido.set(dados);
            erro.set(e);
        });
        assertNull("ainda não correu: o trabalho é feito fora do thread principal", recebido.get());
        sincronizar(repo);

        assertNull(erro.get());
        assertEquals(1500.0, recebido.get().meses.get("2026-11").receita(), 0);
        assertEquals(1500.0, repo.lerAgora().meses.get("2026-11").receita(), 0);
    }

    @Test
    public void repositorioNaoGravaQuandoUmaRegraEViolada() throws Exception {
        PainelRepository repo = new PainelRepository(ctx);
        AtomicReference<Dados> recebido = new AtomicReference<>();
        AtomicReference<String> erro = new AtomicReference<>();

        repo.executar(d -> {
            throw new RegraException(R.string.erro_zona_desconhecida, "roxa");
        }, (dados, e) -> {
            recebido.set(dados);
            erro.set(e);
        });
        sincronizar(repo);

        assertNull(recebido.get());
        assertNotNull(erro.get());
        assertTrue(erro.get(), erro.get().contains("roxa"));
        assertFalse(repo.lerAgora().meses.containsKey("2026-11"));
    }

    @Test
    public void carregarEntregaOsDadosNoThreadPrincipal() throws Exception {
        PainelRepository repo = new PainelRepository(ctx);
        AtomicReference<Boolean> noPrincipal = new AtomicReference<>();
        repo.carregar((dados, e) -> noPrincipal.set(Looper.myLooper() == Looper.getMainLooper() && dados != null));
        sincronizar(repo);
        assertEquals(Boolean.TRUE, noPrincipal.get());
    }
}
