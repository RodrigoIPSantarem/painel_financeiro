package pt.painelfinanceiro.app.ui;

import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.RadioButton;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import pt.painelfinanceiro.app.R;
import pt.painelfinanceiro.app.data.PainelRepository;
import pt.painelfinanceiro.app.domain.Dados;
import pt.painelfinanceiro.app.domain.DadosJson;
import pt.painelfinanceiro.app.domain.EditorProtocolo;
import pt.painelfinanceiro.app.domain.Operacoes;
import pt.painelfinanceiro.app.domain.RegraException;

/*
 * DadosActivity.java
 *
 * Ecrã "Dados": tudo o que mexe nos dados em bloco.
 *  - Exportar uma cópia de segurança (ficheiro JSON) e importá-la (juntar aos dados atuais ou substituí-los);
 *  - Importar os parâmetros pessoais do protocolo (JSON) e voltar aos de exemplo;
 *  - Carregar dados de exemplo fictícios (para experimentar ou para a demonstração);
 *  - Apagar tudo.
 *
 * FICHEIROS SEM PERMISSÕES (matéria de ficheiros, CP5 da FUC):
 * em vez de pedir permissão para ler/escrever no armazenamento, usamos o SELETOR DE FICHEIROS DO SISTEMA
 * (Storage Access Framework). O utilizador escolhe o ficheiro e o sistema dá à app acesso só a esse ficheiro,
 * através de um Uri. Abre-se com registerForActivityResult (a forma moderna de startActivityForResult).
 *
 * Ler e escrever ficheiros pode demorar: corre no Executor do repositório (fora do thread principal),
 * e a mensagem volta ao ecrã com runOnUiThread.
 */
public class DadosActivity extends BaseActivity {
    public final static String STAMP = "@DadosActivity"; // etiqueta das mensagens no Logcat (como o professor)

    // juntar ou substituir: escolhido nos RadioButton antes de abrir o seletor
    Operacoes.Modo mModoEscolhido = Operacoes.Modo.JUNTAR;

    /*
     * Os três "lançadores" do seletor de ficheiros. Têm de ser criados quando a Activity é criada
     * (aqui, como membros), não dentro de um clique. A lambda é a resposta: o Uri do ficheiro escolhido
     * (ou null, se o utilizador cancelar).
     */
    // "Guardar como...": cria um ficheiro novo
    final ActivityResultLauncher<String> mEscolherDestino =
        registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), uri -> {
            if (uri != null) exportar(uri);
        });
    // "Abrir...": escolhe um ficheiro existente (cópia de segurança)
    final ActivityResultLauncher<String[]> mEscolherOrigem =
        registerForActivityResult(new ActivityResultContracts.OpenDocument(), (Uri uri) -> {
            if (uri != null) importar(uri, mModoEscolhido);
        });
    // "Abrir...": escolhe o ficheiro com os parâmetros do protocolo
    final ActivityResultLauncher<String[]> mEscolherProtocolo =
        registerForActivityResult(new ActivityResultContracts.OpenDocument(), (Uri uri) -> {
            if (uri != null) importarProtocolo(uri);
        });

    @Override
    protected int separador() {
        return DADOS;
    }//separador

    // ---- listeners em membros ----

    /* Os botões do ecrã. Os que apagam dados pedem confirmação primeiro. */
    View.OnClickListener mBtnHandler = new View.OnClickListener() {
        @Override
        public void onClick(View pV) {
            int id = pV.getId();
            if (id == R.id.idBtnExportar) {
                mEscolherDestino.launch("painel-dados-" + LocalDate.now() + ".json"); // nome sugerido
            }
            else if (id == R.id.idBtnImportar) {
                escolherImportacao();
            }
            else if (id == R.id.idBtnImportarProtocolo) {
                mEscolherProtocolo.launch(new String[]{"*/*"}); // "*/*": qualquer tipo de ficheiro
            }
            else if (id == R.id.idBtnReporProtocolo) {
                confirmar(R.string.confirmar_repor, DadosActivity.this::reporProtocolo);
            }
            else if (id == R.id.idBtnExemplo) {
                confirmar(R.string.confirmar_exemplo, DadosActivity.this::carregarExemplo);
            }
            else if (id == R.id.idBtnApagar) {
                confirmar(R.string.confirmar_apagar, DadosActivity.this::apagarTudo);
            }
        }//onClick
    };//mBtnHandler

    // ---- ciclo de vida ----

    @Override
    protected void onCreate(Bundle pSavedInstanceState) {
        super.onCreate(pSavedInstanceState);
        iniciar(R.layout.activity_dados, pSavedInstanceState);
        init();
    }//onCreate

    void init() {
        // behaviors (este ecrã não guarda Views em membros: só tem botões e dois textos)
        int[] botoes = {
            R.id.idBtnExportar, R.id.idBtnImportar, R.id.idBtnImportarProtocolo,
            R.id.idBtnReporProtocolo, R.id.idBtnExemplo, R.id.idBtnApagar
        };
        for (int id : botoes) findViewById(id).setOnClickListener(mBtnHandler);
    }//init

    /** Volta a ler os dados sempre que o ecrã reaparece. */
    @Override
    protected void onResume() {
        super.onResume();
        carregarDados();
    }//onResume

    /** Mostra quantos meses e registos há neste aparelho e se o protocolo em uso é o pessoal ou o de exemplo. */
    @Override
    protected void aoReceberDados(Dados pDados) {
        ((TextView) findViewById(R.id.idTvResumoDados)).setText(
            getString(R.string.neste_aparelho, pDados.meses.size(), pDados.registos.size()));
        boolean bPessoal = pDados.protocoloValores.size() > 0;
        ((TextView) findViewById(R.id.idTvProtocolo)).setText(bPessoal ? R.string.protocolo_pessoal : R.string.protocolo_exemplo);
        findViewById(R.id.idBtnReporProtocolo).setVisibility(bPessoal ? View.VISIBLE : View.GONE);
    }//aoReceberDados

    /** Importar: substituir apaga os dados atuais, por isso pede confirmação antes de abrir o seletor. */
    void escolherImportacao() {
        boolean bSubstituir = ((RadioButton) findViewById(R.id.idRbSubstituir)).isChecked();
        mModoEscolhido = bSubstituir ? Operacoes.Modo.SUBSTITUIR : Operacoes.Modo.JUNTAR;
        if (bSubstituir) confirmar(R.string.confirmar_substituir, () -> mEscolherOrigem.launch(new String[]{"*/*"}));
        else mEscolherOrigem.launch(new String[]{"*/*"});
    }//escolherImportacao

    /** Mostra um diálogo de confirmação e só corre pAcao se o utilizador confirmar. */
    void confirmar(int pMensagem, Runnable pAcao) {
        new MaterialAlertDialogBuilder(this)
            .setMessage(pMensagem)
            .setPositiveButton(R.string.confirmar, (dialogo, i) -> pAcao.run())
            .setNegativeButton(R.string.cancelar, null)
            .show();
    }//confirmar

    /** Corre uma alteração (em segundo plano) e, no fim, mostra a mensagem de sucesso e atualiza o resumo. */
    void executar(PainelRepository.Operacao pOperacao, int pMensagemSucesso) {
        mRepo.executar(pOperacao, resposta(novos -> {
            mensagem(pMensagemSucesso);
            aoReceberDados(novos);
        }));
    }//executar

    // ================================================================== exportar e importar

    /**
     * Escreve a cópia de segurança (JSON, feito pela classe DadosJson com a biblioteca Gson)
     * no ficheiro escolhido. "wt" = escrever, apagando o que lá estivesse (truncate).
     * try-with-resources: o OutputStream fecha-se sozinho no fim, mesmo se houver erro.
     */
    void exportar(Uri pDestino) {
        mRepo.io().execute(() -> {
            int msg;
            try (OutputStream os = getContentResolver().openOutputStream(pDestino, "wt")) {
                if (os == null) throw new IOException("sem fluxo de escrita");
                os.write(DadosJson.paraJson(mRepo.lerAgora()).getBytes(StandardCharsets.UTF_8));
                msg = R.string.msg_exportado;
            }
            catch (IOException | RuntimeException e) {
                Log.e(STAMP, "Falha ao exportar", e);
                msg = R.string.msg_erro_ficheiro;
            }
            int resultado = msg;
            // de volta ao thread principal para mostrar a mensagem (as Views só se mexem lá)
            runOnUiThread(() -> {
                if (vivo()) mensagem(resultado);
            });
        });
    }//exportar

    /**
     * Lê o ficheiro escolhido, valida-o (DadosJson.deJson lança RegraException se estiver errado)
     * e junta-o ou substitui os dados atuais. Um ficheiro inválido mostra uma mensagem e não altera nada.
     */
    void importar(Uri pOrigem, Operacoes.Modo pModo) {
        mRepo.io().execute(() -> {
            try {
                Dados novo = DadosJson.deJson(lerTexto(pOrigem));
                int msg = pModo == Operacoes.Modo.JUNTAR ? R.string.msg_juntado : R.string.msg_substituido;
                runOnUiThread(() -> {
                    if (vivo()) executar(atual -> Operacoes.importar(atual, novo, pModo), msg);
                });
            }
            catch (RegraException e) {
                String texto = mRepo.texto(e); // a mensagem da regra, no idioma atual
                runOnUiThread(() -> {
                    if (vivo()) mensagem(texto);
                });
            }
            catch (IOException | RuntimeException e) {
                Log.e(STAMP, "Falha ao importar", e);
                runOnUiThread(() -> {
                    if (vivo()) mensagem(R.string.msg_erro_ficheiro);
                });
            }
        });
    }//importar

    /** Lê um ficheiro JSON com os parâmetros pessoais do protocolo e guarda-os depois de os validar. */
    void importarProtocolo(Uri pOrigem) {
        mRepo.io().execute(() -> {
            try {
                JsonObject json = DadosJson.objeto(lerTexto(pOrigem));
                runOnUiThread(() -> {
                    if (vivo()) executar(d -> Operacoes.definirProtocolo(d, json, PainelRepository.agora()),
                        R.string.msg_protocolo_guardado);
                });
            }
            catch (RegraException e) {
                String texto = mRepo.texto(e);
                runOnUiThread(() -> {
                    if (vivo()) mensagem(texto);
                });
            }
            catch (IOException | RuntimeException e) {
                Log.e(STAMP, "Falha ao importar o protocolo", e);
                runOnUiThread(() -> {
                    if (vivo()) mensagem(R.string.msg_erro_ficheiro);
                });
            }
        });
    }//importarProtocolo

    /** Volta a usar os parâmetros de exemplo, descartando os pessoais. */
    void reporProtocolo() {
        executar(d -> EditorProtocolo.repor(d, PainelRepository.agora()), R.string.msg_protocolo_reposto);
    }//reporProtocolo

    /** Substitui os dados por dados fictícios (dois anos de meses e registos), para experimentar a app. */
    void carregarExemplo() {
        executar(d -> Operacoes.exemploFicticio(LocalDate.now(), PainelRepository.agora()), R.string.msg_exemplo);
    }//carregarExemplo

    /** Apaga todos os dados, ficando como numa instalação nova. */
    void apagarTudo() {
        executar(d -> Dados.vazios(PainelRepository.agora()), R.string.msg_apagado);
    }//apagarTudo

    /**
     * Lê um ficheiro inteiro como texto UTF-8, aos bocados de 8 KB (como o readFromFile da AmUtil,
     * mas com bytes em vez de linhas, para não perder as quebras de linha do JSON).
     */
    String lerTexto(Uri pUri) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(pUri)) {
            if (in == null) throw new IOException("sem fluxo de leitura");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] bocado = new byte[8192];
            int lidos;
            while ((lidos = in.read(bocado)) > 0) out.write(bocado, 0, lidos);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }//lerTexto
}//DadosActivity
