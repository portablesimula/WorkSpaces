package client;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import org.eclipse.lsp4j.ClientInfo;
import org.eclipse.lsp4j.DidOpenTextDocumentParams;
import org.eclipse.lsp4j.InitializeParams;
import org.eclipse.lsp4j.InitializeResult;
import org.eclipse.lsp4j.TextDocumentItem;
import org.eclipse.lsp4j.TraceValue;

import simula.lsp.SimulaTextDocumentService;
import simula.lsp.exec.SimulaExecutor;
import simula.lsp.utilities.LspGlobal;
import simula.lsp.utilities.Option;

public class TestBatchLauncher {

	public static void run(String fileName, List<String> argv) {
		// Remove time, date, and headers from Logger output.
		System.setProperty("java.util.logging.SimpleFormatter.format", "%4$s: %5$s%n");

		// Parse runtime arguments.
		String[] args = argv.toArray(new String[0]);
		Option.decodeArguments(args);

		// Start SimulaLanguageServer and Connect
		LspGlobal.initiate();
		LspGlobal.INLINE_CONNECTED = true;
//		Util.println("TestBatchLauncher.run: before CoreGlobal.simulaLanguageServer.connect");
		LspGlobal.simulaLanguageServer.connect(new TestBatchClient());
			
		// Initialize SimulaLanguageServer
//		ClientCapabilities capabilities = null;
		ClientInfo clientInfo = new ClientInfo("SimulaEditor");
		String trace = TraceValue.Off;      // No Tracing
//		String trace = TraceValue.Messages; // Single message trace
//		String trace = TraceValue.Verbose;  // Full systematic trace

		InitializeParams initializeParams = new InitializeParams();
//		initializeParams.setCapabilities(capabilities);
		initializeParams.setClientInfo(clientInfo);
		initializeParams.setTrace(trace);
		@SuppressWarnings("unused")
		InitializeResult result = LspGlobal.simulaLanguageServer.initialize_local(initializeParams);
			
//		SimulaCoreInitialize.initiate(argv);
		
//		String documentUri = fileName;
		// Convert the Path/File to a valid URI string:
		Path filePath = Paths.get(fileName);
		String documentUri = filePath.toUri().toString(); 
		
		int version = 1;
		try {
			String content = Files.readString(Path.of(fileName));
			SimulaTextDocumentService simulaTextDocumentService = LspGlobal.getSimulaTextDocumentService();
			TextDocumentItem textDocument = new TextDocumentItem(documentUri, "Simula", version, content);

			DidOpenTextDocumentParams params = new DidOpenTextDocumentParams();
			params.setTextDocument(textDocument);
//			IO.println("SourceModule.doOpenSimulaModule: " + params);
			simulaTextDocumentService.didOpen(params);
		} catch (IOException e) {
			e.printStackTrace();
		}
//		SimulaExecutor.doBuildAndCodeAndRun(URI.create(documentUri), argv);
		SimulaExecutor.doCodeAndRun(URI.create(documentUri), argv);
	}
}
