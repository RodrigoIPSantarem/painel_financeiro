package pt.painelfinanceiro.app.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.Map;

import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.Tempo;

/*
 * PainelDbHelper.java
 *
 * A BASE DE DADOS SQLITE da app (matéria das aulas: CP5, bases de dados nativas com SQLite),
 * feita como o DBNotes do professor (projeto NotesKeeper): extends SQLiteOpenHelper, com
 * DB_NAME, DB_VERSION, os nomes das tabelas em constantes, e os CREATE TABLE em Strings.
 *
 * TABELAS
 *  - tdefinicoes : 1 linha  (fase de idade, zona de dívida, despesas fixas, fundo de emergência)
 *  - tvalores    : 1 linha por tipo de ativo (quanto tem hoje em cada um)
 *  - tmeses      : 1 linha por mês ("2026-12": receita, investido, ...)
 *  - tregistos   : 1 linha por registo de rentabilidade (data, valores, aportes, levantamentos)
 *  - tmeta       : pares chave-valor (datas de atualização e o protocolo pessoal em JSON)
 * (no ficheiro, as tabelas chamam-se definicoes, valores, meses, registos e meta, sem o "t";
 *  não se mudam os nomes para não estragar as bases de dados já instaladas)
 *
 * Algumas colunas guardam um MAPA (tipo de ativo -> valor) em texto JSON, com a biblioteca Gson.
 *
 * DIFERENÇA PARA O DBNotes: no onUpgrade o professor apaga e volta a criar as tabelas
 * (e deixou um "TODO: backup the data"). Aqui NÃO se perde nada: cada versão nova só ACRESCENTA
 * colunas (ALTER TABLE ... ADD COLUMN), passo a passo, e os dados do utilizador ficam.
 *
 * Esta classe só lê e escreve. As regras estão no domain, que trabalha sobre o objeto Dados.
 * Nunca se chama no thread principal: quem a usa é o PainelRepository, num Executor.
 */
public class PainelDbHelper extends SQLiteOpenHelper {
    public final static String STAMP = "@PainelDbHelper";

    public final static String DB_NAME = "painel.db";
    /*
     * Versões:
     * 1 - tabelas base;
     * 2 - os registos guardam o capital investido;
     * 3 - os meses guardam o plano fixado (marcar um tipo de ativo de cada vez)
     *     e os registos guardam os tipos além dos quatro de base;
     * 4 - os meses guardam a divisão da receita fixada (um mês investido não muda com as definições).
     */
    public final static int DB_VERSION = 4;

    // ---- nomes das tabelas ----
    public final static String
        TDEFINICOES = "definicoes",
        TVALORES = "valores",
        TMESES = "meses",
        TREGISTOS = "registos",
        TMETA = "meta";

    // ---- chaves da tabela meta ----
    final static String META_VALORES_ATUALIZADO_EM = "valoresAtualizadoEm";
    final static String META_PROTOCOLO_JSON = "protocoloJson";
    final static String META_PROTOCOLO_ATUALIZADO_EM = "protocoloAtualizadoEm";

    // ---- as tabelas como estavam na versão 1 ----
    public final static String
        CREATE_TABLE_TDEFINICOES = String.format(
            "CREATE TABLE %s (" +
            "id INTEGER PRIMARY KEY, " +
            "faseIdade TEXT NOT NULL, " +
            "zonaDivida TEXT NOT NULL, " +
            "despesasFixas REAL, " +
            "fundoEmergencia REAL, " +
            "atualizadoEm TEXT)",
            TDEFINICOES
        ),
        CREATE_TABLE_TVALORES = String.format(
            "CREATE TABLE %s (" +
            "pilar TEXT PRIMARY KEY NOT NULL, " +
            "valor REAL NOT NULL)",
            TVALORES
        ),
        CREATE_TABLE_TMESES = String.format(
            "CREATE TABLE %s (" +
            "chave TEXT PRIMARY KEY NOT NULL, " +
            "receita REAL NOT NULL, " +
            "investido REAL, " +
            "aportesJson TEXT, " +
            "somado INTEGER NOT NULL, " +       // boolean: SQLite não tem; 0 = falso, 1 = verdadeiro
            "atualizadoEm TEXT)",
            TMESES
        ),
        CREATE_TABLE_TREGISTOS = String.format(
            "CREATE TABLE %s (" +
            "data TEXT PRIMARY KEY NOT NULL, " +
            "tipo TEXT NOT NULL, " +
            "etfs REAL NOT NULL, " +
            "acoes REAL NOT NULL, " +
            "terras REAL NOT NULL, " +
            "cripto REAL NOT NULL, " +
            "aportes REAL NOT NULL, " +
            "levantamentos REAL NOT NULL, " +
            "atualizadoEm TEXT)",
            TREGISTOS
        ),
        CREATE_TABLE_TMETA = String.format(
            "CREATE TABLE %s (" +
            "chave TEXT PRIMARY KEY NOT NULL, " +
            "valor TEXT)",
            TMETA
        );

    // Gson converte Map <-> texto JSON; o TypeToken diz-lhe que o JSON é um mapa String -> Double
    private final static Gson GSON = new Gson();
    private final static Type MAPA = new TypeToken<LinkedHashMap<String, Double>>() {
    }.getType();

    /** Abre a base de dados da app, na versão atual. */
    public PainelDbHelper(@Nullable Context pContext) {
        this(pContext, DB_NAME, DB_VERSION);
    }//PainelDbHelper

    /** Também usado nos testes, para criar a base de dados com outro nome ou numa versão antiga. */
    public PainelDbHelper(@Nullable Context pContext, String pNome, int pVersao) {
        super(
            pContext,
            pNome,
            null,   // CursorFactory: null = a de omissão
            pVersao
        );
    }//PainelDbHelper

    /*
     * onCreate: o Android chama-o quando a base de dados ainda NÃO existe (primeira vez que a app abre).
     * Cria as tabelas da versão 1 e depois aplica as atualizações até à versão atual,
     * para uma instalação nova ficar exatamente igual a uma atualizada.
     */
    @Override
    public void onCreate(SQLiteDatabase pDB) {
        criarTabelasV1(pDB);
        onUpgrade(pDB, 1, DB_VERSION);
    }//onCreate

    /** As tabelas tal como estavam na versão 1 (usado também nos testes da atualização). */
    public static void criarTabelasV1(SQLiteDatabase pDB) {
        pDB.execSQL(CREATE_TABLE_TDEFINICOES);
        pDB.execSQL(CREATE_TABLE_TVALORES);
        pDB.execSQL(CREATE_TABLE_TMESES);
        pDB.execSQL(CREATE_TABLE_TREGISTOS);
        pDB.execSQL(CREATE_TABLE_TMETA);
    }//criarTabelasV1

    /*
     * onUpgrade: o Android chama-o quando a base de dados instalada tem uma versão MAIS ANTIGA que DB_VERSION
     * (por exemplo, o utilizador atualizou a app). Cada "if" acrescenta o que mudou nessa versão;
     * uma base de dados na versão 1 passa pelos três passos, uma na versão 3 só pelo último.
     */
    @Override
    public void onUpgrade(SQLiteDatabase pDB, int pOldVersion, int pNewVersion) {
        if (pOldVersion < 2) {
            pDB.execSQL("ALTER TABLE " + TREGISTOS + " ADD COLUMN investido REAL");
        }
        if (pOldVersion < 3) {
            pDB.execSQL("ALTER TABLE " + TMESES + " ADD COLUMN previstoJson TEXT");
            pDB.execSQL("ALTER TABLE " + TREGISTOS + " ADD COLUMN outrosJson TEXT");
        }
        if (pOldVersion < 4) {
            pDB.execSQL("ALTER TABLE " + TMESES + " ADD COLUMN quotasJson TEXT");
        }
    }//onUpgrade

    // ================================================================== ler

    /**
     * Lê a base de dados toda para um objeto Dados.
     * Cada tabela lê-se com db.query(...) que devolve um Cursor (um "apontador" que percorre as linhas:
     * moveToFirst / moveToNext). try-with-resources fecha o Cursor sozinho no fim.
     * NÃO chamar no thread principal.
     */
    public Dados lerTudo() {
        SQLiteDatabase db = getReadableDatabase();
        Dados d = Dados.vazios(Tempo.agora());

        // definições (uma só linha)
        try (Cursor c = db.query(TDEFINICOES, null, null, null, null, null, null)) {
            if (c.moveToFirst()) {
                d.definicoes = new Dados.Definicoes(
                    texto(c, "faseIdade"),
                    texto(c, "zonaDivida"),
                    decimal(c, "despesasFixas"),
                    decimal(c, "fundoEmergencia"),
                    texto(c, "atualizadoEm")
                );
            }
        }

        // valores por tipo de ativo, pela ordem em que foram gravados (rowid)
        try (Cursor c = db.query(TVALORES, null, null, null, null, null, "rowid")) {
            while (c.moveToNext()) {
                d.valores.put(texto(c, "pilar"), c.getDouble(c.getColumnIndexOrThrow("valor")));
            }
        }

        // meses, por ordem da chave ("2025-01", "2025-02", ...)
        try (Cursor c = db.query(TMESES, null, null, null, null, null, "chave")) {
            while (c.moveToNext()) {
                d.meses.put(texto(c, "chave"), new Dados.Mes(
                    c.getDouble(c.getColumnIndexOrThrow("receita")),
                    decimal(c, "investido"),
                    mapa(c, "aportesJson"),
                    c.getInt(c.getColumnIndexOrThrow("somado")) != 0,
                    texto(c, "atualizadoEm"),
                    mapa(c, "previstoJson"),
                    mapa(c, "quotasJson")
                ));
            }
        }

        // registos de rentabilidade, por data
        try (Cursor c = db.query(TREGISTOS, null, null, null, null, null, "data")) {
            while (c.moveToNext()) {
                d.registos.add(new Dados.Registo(
                    texto(c, "data"),
                    texto(c, "tipo"),
                    c.getDouble(c.getColumnIndexOrThrow("etfs")),
                    c.getDouble(c.getColumnIndexOrThrow("acoes")),
                    c.getDouble(c.getColumnIndexOrThrow("terras")),
                    c.getDouble(c.getColumnIndexOrThrow("cripto")),
                    c.getDouble(c.getColumnIndexOrThrow("aportes")),
                    c.getDouble(c.getColumnIndexOrThrow("levantamentos")),
                    texto(c, "atualizadoEm"),
                    decimal(c, "investido"),
                    mapa(c, "outrosJson")
                ));
            }
        }

        // pares chave-valor
        try (Cursor c = db.query(TMETA, null, null, null, null, null, null)) {
            while (c.moveToNext()) {
                String valor = texto(c, "valor");
                switch (texto(c, "chave")) {
                    case META_VALORES_ATUALIZADO_EM:
                        d.valoresAtualizadoEm = valor;
                        break;
                    case META_PROTOCOLO_ATUALIZADO_EM:
                        d.protocoloAtualizadoEm = valor;
                        break;
                    case META_PROTOCOLO_JSON:
                        d.protocoloValores = valor == null ? new JsonObject() : JsonParser.parseString(valor).getAsJsonObject();
                        break;
                    default:
                        break;
                }
            }
        }
        return d;
    }//lerTudo

    // ================================================================== escrever

    /**
     * Grava o objeto Dados por inteiro, numa TRANSAÇÃO: ou grava tudo, ou não grava nada.
     * Se alguma coisa falhar a meio (por exemplo, falta de espaço), endTransaction sem
     * setTransactionSuccessful desfaz tudo, e a base de dados fica como estava.
     * ContentValues = os pares coluna -> valor de uma linha a inserir (como no insertNote do professor).
     */
    public void substituirTudo(Dados pDados) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            // 1 - apagar o conteúdo de todas as tabelas
            for (String tabela : new String[]{TDEFINICOES, TVALORES, TMESES, TREGISTOS, TMETA}) {
                db.delete(tabela, null, null);
            }

            // 2 - definições
            ContentValues def = new ContentValues();
            def.put("id", 1);
            def.put("faseIdade", pDados.definicoes.faseIdade());
            def.put("zonaDivida", pDados.definicoes.zonaDivida());
            def.put("despesasFixas", pDados.definicoes.despesasFixas());
            def.put("fundoEmergencia", pDados.definicoes.fundoEmergencia());
            def.put("atualizadoEm", pDados.definicoes.atualizadoEm());
            db.insertOrThrow(TDEFINICOES, null, def);

            // 3 - valores
            for (Map.Entry<String, Double> v : pDados.valores.entrySet()) {
                ContentValues cv = new ContentValues();
                cv.put("pilar", v.getKey());
                cv.put("valor", v.getValue());
                db.insertOrThrow(TVALORES, null, cv);
            }

            // 4 - meses (os mapas vão em texto JSON)
            for (Map.Entry<String, Dados.Mes> e : pDados.meses.entrySet()) {
                Dados.Mes m = e.getValue();
                ContentValues cv = new ContentValues();
                cv.put("chave", e.getKey());
                cv.put("receita", m.receita());
                cv.put("investido", m.investido());
                cv.put("aportesJson", m.aportes() == null ? null : GSON.toJson(m.aportes()));
                cv.put("somado", m.somado() ? 1 : 0);
                cv.put("atualizadoEm", m.atualizadoEm());
                cv.put("previstoJson", m.previsto() == null ? null : GSON.toJson(m.previsto()));
                cv.put("quotasJson", m.quotas() == null ? null : GSON.toJson(m.quotas()));
                db.insertOrThrow(TMESES, null, cv);
            }

            // 5 - registos
            for (Dados.Registo r : pDados.registos) {
                ContentValues cv = new ContentValues();
                cv.put("data", r.data());
                cv.put("tipo", r.tipo());
                cv.put("etfs", r.etfs());
                cv.put("acoes", r.acoes());
                cv.put("terras", r.terras());
                cv.put("cripto", r.cripto());
                cv.put("aportes", r.aportes());
                cv.put("levantamentos", r.levantamentos());
                cv.put("atualizadoEm", r.atualizadoEm());
                cv.put("investido", r.investido());
                cv.put("outrosJson", r.outros().isEmpty() ? null : GSON.toJson(r.outros()));
                db.insertOrThrow(TREGISTOS, null, cv);
            }

            // 6 - meta
            meta(db, META_VALORES_ATUALIZADO_EM, pDados.valoresAtualizadoEm);
            meta(db, META_PROTOCOLO_JSON, pDados.protocoloValores.toString());
            meta(db, META_PROTOCOLO_ATUALIZADO_EM, pDados.protocoloAtualizadoEm);

            db.setTransactionSuccessful(); // tudo correu bem: confirmar
        }
        finally {
            db.endTransaction(); // sem o "successful" acima, desfaz tudo
        }
    }//substituirTudo

    // ================================================================== auxiliares

    /** Grava um par chave-valor na tabela meta. */
    static void meta(SQLiteDatabase pDB, String pChave, String pValor) {
        ContentValues cv = new ContentValues();
        cv.put("chave", pChave);
        cv.put("valor", pValor);
        pDB.insertOrThrow(TMETA, null, cv);
    }//meta

    /** Lê uma coluna de texto; devolve null quando o valor é NULL na base de dados. */
    static String texto(Cursor pC, String pColuna) {
        int i = pC.getColumnIndexOrThrow(pColuna);
        return pC.isNull(i) ? null : pC.getString(i);
    }//texto

    /** Lê uma coluna com um mapa em JSON (tipo de ativo -> valor); devolve null quando está vazia. */
    static Map<String, Double> mapa(Cursor pC, String pColuna) {
        String json = texto(pC, pColuna);
        return json == null ? null : GSON.<LinkedHashMap<String, Double>>fromJson(json, MAPA);
    }//mapa

    /** Lê uma coluna decimal; devolve null quando o valor é NULL (getDouble daria 0, o que não é o mesmo). */
    static Double decimal(Cursor pC, String pColuna) {
        int i = pC.getColumnIndexOrThrow(pColuna);
        return pC.isNull(i) ? null : pC.getDouble(i);
    }//decimal
}//PainelDbHelper
