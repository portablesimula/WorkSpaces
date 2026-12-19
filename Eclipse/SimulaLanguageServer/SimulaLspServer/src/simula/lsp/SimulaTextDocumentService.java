package simula.lsp;

import org.eclipse.lsp4j.*;
import org.eclipse.lsp4j.jsonrpc.CompletableFutures;
import org.eclipse.lsp4j.jsonrpc.ResponseErrorException;
import org.eclipse.lsp4j.jsonrpc.messages.Either;
import org.eclipse.lsp4j.jsonrpc.messages.ResponseError;
import org.eclipse.lsp4j.jsonrpc.messages.ResponseErrorCode;
import org.eclipse.lsp4j.services.TextDocumentService;

import simula.lsp.builder.DocumentTextUpdater;
import simula.lsp.builder.SimulaBuilder;
import simula.lsp.utilities.LOG;
import simula.lsp.utilities.LspGlobal;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

import java.util.concurrent.CompletableFuture;
import java.util.List;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;

public class SimulaTextDocumentService implements TextDocumentService {

    public SimulaTextDocumentService(SimulaLanguageServer myLanguageServer) {
		// TODO Auto-generated constructor stub
    	semanticTokensFull(null);
	}

    
    // *****************************
    // *** Notification: didOpen ***
    // *****************************
	/// The document open notification is sent from the client to the server to signal
	/// newly opened text documents. The document's truth is now managed by the client
	/// and the server must not try to read the document's truth using the document's uri.
    @Override
    public void didOpen(DidOpenTextDocumentParams params) {
    	try {
    		TextDocumentItem itm = params.getTextDocument();
    		String documentUri = itm.getUri();
    		String sourceCode = itm.getText();
    		// TODO: Store file content in an internal cache and trigger validations
    		int version = itm.getVersion();
    		LOG.trace("\nGot Notification: didOpen: " + documentUri);
    		didOpen_internal(URI.create(documentUri), version, sourceCode);
    	} catch(Throwable e) {
    		LOG.severe("SimulaTextDocumentService.didOpen: Got exception: " + e);
    	}
    }
    
    public static void didOpen_internal(final URI documentUri, final int version, final String sourceCode) {
    	Util.println("SimulaTextDocumentService.didOpen_internal: Version=" + version + ", URI=" + documentUri);
    	if(DocumentSet.getDocument(documentUri) != null) {
    		Util.IERR("SimulaTextDocumentService.didOpen_internal: DOKUMENTET FINNES FRA FØR: " + documentUri);
    	}
    	LspDocument lspDocument = new LspDocument(documentUri, version, sourceCode);
    	DocumentSet.putDocument(documentUri, lspDocument);
    	DocumentSet.printOpenDocuments("SimulaTextDocumentService.didOpen_internal: openDocuments: ");
    	
		if(Option.TESTING_BUILDING) {
	    	lspDocument.currentSimBuilder = new SimulaBuilder(lspDocument);
			lspDocument.currentSimBuilder.doBuilding();
			lspDocument.publishDiagnostics();
		}
    	Util.println("SimulaTextDocumentService.didOpen_internal: RETURNS");
    }

    
    // *******************************
    // *** Notification: didChange ***
    // *******************************
    /// The document change notification is sent from the client to the server to
	/// signal changes to a text document.
    @Override
    public void didChange(DidChangeTextDocumentParams params) {
    	try {
    		String documentUri = params.getTextDocument().getUri();
    		// The changes array contains the delta updates or full text
    		List<TextDocumentContentChangeEvent> changes = params.getContentChanges();
    		LOG.trace("\nGot Notification: SimulaTextDocumentService.didChange: " + documentUri);
    		didChange_internal(URI.create(documentUri), changes);
    	} catch(Throwable e) {
    		LOG.severe("SimulaTextDocumentService.didChange: Got exception: " + e);
    	}
    }
    
	public static void didChange_internal(final URI documentUri, final List<TextDocumentContentChangeEvent> changes) {
    	LOG.trace("SimulaTextDocumentService.didChange_internal: BEGIN");
    	LspDocument lspDocument = DocumentSet.getDocument(documentUri);
    	lspDocument.sourceLines = DocumentTextUpdater.applyChanges(lspDocument.sourceLines, changes);
    	
		if(Option.TESTING_BUILDING) {
	    	lspDocument.currentSimBuilder = new SimulaBuilder(lspDocument);
			lspDocument.currentSimBuilder.doBuilding();
			lspDocument.publishDiagnostics();
		}
    	LOG.trace("SimulaTextDocumentService.didChange_internal: RETURNS");
	}

	
    // *****************************
    // *** Notification: didSave ***
    // *****************************
	/// The document save notification is sent from the client to the server when
	/// the document is saved in the client.
    @Override
    public void didSave(DidSaveTextDocumentParams params) {
    	try {
    		String documentUri = params.getTextDocument().getUri();
    		// Handle post-save hooks if necessary
    		LOG.trace("\nGot Notification: didSave: " + documentUri);
    		didSave_internal(URI.create(documentUri));
    	} catch(Throwable e) {
    		LOG.severe("SimulaTextDocumentService.didSave: Got exception: " + e);
    	}
    }

    public static void didSave_internal(final URI documentUri) throws IOException {
    	LspDocument lspDocument = DocumentSet.getDocument(documentUri);
		List<String> sourceLines =  lspDocument.sourceLines;
		if(Option.CHG_VERIFY)
			LspDocument.verifyFileContent(documentUri, sourceLines);
	}

    
    // ******************************
    // *** Notification: didClose ***
    // ******************************
	/// The document close notification is sent from the client to the server
	/// when the document got closed in the client. The document's truth now
	/// exists where the document's uri points to (e.g. if the document's uri is
	/// a file uri the truth now exists on disk).
    @Override
    public void didClose(DidCloseTextDocumentParams params) {
    	try {
    		String documentUri = params.getTextDocument().getUri();
    		LOG.trace("\nGot Notification: didClose: " + documentUri);
    		didClose_internal(URI.create(documentUri));
    	} catch(Throwable e) {
    		LOG.severe("SimulaTextDocumentService.didClose: Got exception: " + e);
    	}
    }
	
	public static void didClose_internal(final URI documentUri) {
		DocumentSet.printOpenDocuments("LspDocument.didClose: openDocuments: ");
        DocumentSet.remove(documentUri);
        LOG.trace("LspDocument.didClose: " + documentUri);
//        LOG.trace("LspDocument.didClose: openDocuments: " + openDocuments);
	}

    
    private static final boolean TRACE_semanticTokensFull = false;// true;
	/// The textDocument/semanticTokens/full request is sent from the client
	/// to the server to return the semantic tokens for a whole file.
//    @Override
//	public CompletableFuture<SemanticTokens> semanticTokensFull(SemanticTokensParams params) {
//        return CompletableFuture.supplyAsync(() -> {
//        	return semanticTokensFull_Local(params);
//        });
//	}
    @Override
    public CompletableFuture<SemanticTokens> semanticTokensFull(SemanticTokensParams params) {
    	if(TRACE_semanticTokensFull) {
    		Util.println("SimulaTextDocumentService.semanticTokensFull: params: " + params);
    	}
        // 1. Use computeAsync to automatically hook into LSP cancellation tokens
        return CompletableFutures.computeAsync(cancelToken -> {
            // Check if the client canceled the request before starting heavy computation
            cancelToken.checkCanceled();
            try {
                SemanticTokens semanticTokens = semanticTokensFull_Local(params);
                cancelToken.checkCanceled();
                return semanticTokens;
            } catch (Exception e) {
            	Util.printError("SimulaTextDocumentService.semanticTokensFull: Exception: " + e);
            	if(LspGlobal.debugConsole != null)
            		e.printStackTrace(LspGlobal.debugConsole.getErrorStream());
            	try { Thread.sleep(10); } catch (InterruptedException e1) {	}
            	
                // 2. Handle internal exceptions and translate them into LSP errors
                ResponseError error = new ResponseError(
                    ResponseErrorCode.InternalError, 
                    "Failed to compute semantic tokens: " + e.getMessage(), 
                    null
                );
                throw new ResponseErrorException(error);
            }
        });
    }
    public SemanticTokens semanticTokensFull_Local(SemanticTokensParams params) {
    	if(params == null) {
    		return null;
    	}
    	String documentUri = params.getTextDocument().getUri();
    	LOG.trace("\nGot Request: semanticTokensFull: " + documentUri);
//    	LOG.severe("SimulaCoreExports.semanticTokensFull NOT IMPL");
    	List<Integer> tokens = LspDocument.semanticTokensFull(URI.create(documentUri));
    	return new SemanticTokens(tokens);
    }

    
    // Request: Provide auto-completion suggestions
    @Override
    public CompletableFuture<Either<List<CompletionItem>, CompletionList>> completion(CompletionParams position) {
        return CompletableFuture.supplyAsync(() -> {
            List<CompletionItem> items = new ArrayList<>();
            
            // Example completion item
            CompletionItem item = new CompletionItem();
            item.setLabel("HelloWorld");
            item.setKind(CompletionItemKind.Keyword);
            item.setInsertText("Hello World!");
            items.add(item);
            
            return Either.forLeft(items);
        });
    }
}
