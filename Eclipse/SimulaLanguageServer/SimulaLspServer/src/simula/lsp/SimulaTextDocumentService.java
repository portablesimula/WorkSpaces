package simula.lsp;

import org.eclipse.lsp4j.*;
import org.eclipse.lsp4j.jsonrpc.CompletableFutures;
import org.eclipse.lsp4j.jsonrpc.ResponseErrorException;
import org.eclipse.lsp4j.jsonrpc.messages.Either;
import org.eclipse.lsp4j.jsonrpc.messages.ResponseError;
import org.eclipse.lsp4j.jsonrpc.messages.ResponseErrorCode;
import org.eclipse.lsp4j.services.TextDocumentService;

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

/// @author Øystein Myhre Andersen
/// @author Google AI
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
    		if(Option.verbose) Util.println("\nGot Notification: didOpen: " + documentUri);
    		didOpen_internal(URI.create(documentUri), version, sourceCode);
    	} catch(Throwable e) {
//    		Util.println("SimulaTextDocumentService.didOpen: Got exception: " + e);
//    		Util.dumpStack("SimulaTextDocumentService.didOpen: Got exception: " + e);
    		e.printStackTrace();
    		LOG.severe("SimulaTextDocumentService.didOpen: Got exception: " + e);
    	}
    }
    
    public static void didOpen_internal(final URI documentUri, final int version, final String sourceCode) {
    	if(Option.verbose) Util.println("SimulaTextDocumentService.didOpen_internal: Version=" + version + ", URI=" + documentUri);
    	if(DocumentSet.getDocument(documentUri) != null) {
    		Util.IERR("SimulaTextDocumentService.didOpen_internal: DOKUMENTET FINNES FRA FØR: " + documentUri);
    	}
    	LspDocument lspDocument = new LspDocument(documentUri, version, sourceCode);
    	DocumentSet.putDocument(documentUri, lspDocument);
//    	DocumentSet.printOpenDocuments("SimulaTextDocumentService.didOpen_internal: openDocuments: ");
    	
    	lspDocument.currentSimBuilder = new SimulaBuilder(lspDocument);
 		lspDocument.currentSimBuilder.doBuilding();
 		lspDocument.publishDiagnostics();
 		if(Option.verbose) Util.println("SimulaTextDocumentService.didOpen_internal: RETURNS");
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
    		if(Option.verbose) Util.println("\nGot Notification: SimulaTextDocumentService.didChange: " + documentUri);
    		didChange_internal(URI.create(documentUri), changes);
    	} catch(Throwable e) {
    		LOG.severe("SimulaTextDocumentService.didChange: Got exception: " + e);
    	}
    }
    
	public static void didChange_internal(final URI documentUri, final List<TextDocumentContentChangeEvent> changes) {
		if(Option.verbose) Util.println("SimulaTextDocumentService.didChange_internal: BEGIN");
    	LspDocument lspDocument = DocumentSet.getDocument(documentUri);
    	lspDocument.documentCash.applyChanges(changes);
    	
    	lspDocument.currentSimBuilder = new SimulaBuilder(lspDocument);
		lspDocument.currentSimBuilder.doBuilding();
		lspDocument.publishDiagnostics();
		if(Option.verbose) Util.println("SimulaTextDocumentService.didChange_internal: RETURNS");
	}


	
    // ******************************
    // *** Notification: willSave ***
    // ******************************
	///The document will save notification is sent from the client to the server before the document is actually saved.
//	public static void willSave(WillSaveTextDocumentParams params, SimulaLanguageServer server) {
	public static void willSave(final URI documentUri, final String reason) {
//    	LspDocument lspDocument = openDocuments.get(documentUri);

		// 2. Add your pre-save routine here
		if(Option.verbose) Util.println("\nGot Notification: SimulaTextDocumentService.willSave: " + documentUri + " due to reason: " + reason);

		// Since TextDocumentSyncKind is 'Full', you already have the latest text state 
		// synchronized via your prior 'didChange' notification handlers.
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
    		if(Option.verbose) Util.println("\nGot Notification: didSave: " + documentUri);
    		didSave_internal(URI.create(documentUri));
    	} catch(Throwable e) {
    		LOG.severe("SimulaTextDocumentService.didSave: Got exception: " + e);
    	}
    }

    public static void didSave_internal(final URI documentUri) throws IOException {
    	LspDocument lspDocument = DocumentSet.getDocument(documentUri);
		if(Option.CHG_VERIFY) {
//			lspDocument.verifyFileContent(documentUri, sourceLines);
			lspDocument.documentCash.verifyFileContent(documentUri);
		}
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
    		if(Option.verbose) Util.println("\nGot Notification: didClose: " + documentUri);
    		didClose_internal(URI.create(documentUri));
    	} catch(Throwable e) {
    		LOG.severe("SimulaTextDocumentService.didClose: Got exception: " + e);
    	}
    }
	
	public static void didClose_internal(final URI documentUri) {
//		DocumentSet.printOpenDocuments("LspDocument_internal.didClose: openDocuments: ");
        DocumentSet.remove(documentUri);
        if(Option.verbose) Util.println("SimulaTextDocumentService.didClose_internal: " + documentUri);
	}

    
    // ***********************************
    // *** Request: semanticTokensFull ***
    // ***********************************
	/// The textDocument/semanticTokens/full request is sent from the client
	/// to the server to return the semantic tokens for a whole file.
    @Override
    public CompletableFuture<SemanticTokens> semanticTokensFull(SemanticTokensParams params) {
    	if(Option.verbose) Util.println("\nGot Request: semanticTokensFull: params: " + params);
    	
        // 1. Use computeAsync to automatically hook into LSP cancellation tokens
        return CompletableFutures.computeAsync(cancelToken -> {
            // Check if the client canceled the request before starting heavy computation
            cancelToken.checkCanceled();
            try {
                SemanticTokens semanticTokens = semanticTokensFull_internal(params);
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
    private SemanticTokens semanticTokensFull_internal(SemanticTokensParams params) {
    	if(params == null) {
    		return null;
    	}
    	String documentUri = params.getTextDocument().getUri();
    	if(Option.verbose) Util.println("\nGot Request: semanticTokensFull_Local: " + documentUri);
    	
//    	List<Integer> tokens = semanticTokensFull_internal(URI.create(documentUri));
    	LspDocument lspDocument = DocumentSet.getDocument(URI.create(documentUri));
    	List<Integer> tokens = lspDocument.currentSimBuilder.semTokenList;
    	if(Option.verbose) Util.println("SimulaTextDocumentService.semanticTokensFull_internal: semanticTokens.size=" + tokens.size());
    	return new SemanticTokens(tokens);
    }
    
    
    // *****************************
    // *** Request: foldingRange ***
    // *****************************
    /// The folding range request is sent from the client to the server to
    /// return all folding ranges found in a given text document.
    @Override
    public CompletableFuture<List<FoldingRange>> foldingRange(FoldingRangeRequestParams params) {
        String uri = params.getTextDocument().getUri();
        URI documentUri = URI.create(uri);
//    	if(Option.verbose)
    		Util.println("\nGot Request: foldingRange: params: " + params);
    	LspDocument lspDocument = DocumentSet.getDocument(documentUri);
        return CompletableFuture.supplyAsync(() -> lspDocument.getFoldingRanges());
    }

    
    // ***************************
    // *** Request: completion ***
    // ***************************
    /// Request: Provide auto-completion suggestions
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
