package simula.lsp;

import java.net.URI;
import java.util.concurrent.ConcurrentHashMap;

import simula.lsp.utilities.Util;

public class DocumentSet {

    // Nøkkelen er filens URI (f.eks. file:///path/to/file.txt)
    private static final ConcurrentHashMap<URI, LspDocument> openDocuments = new ConcurrentHashMap<>();

    public static LspDocument getDocument(URI documentUri)  {
    	LspDocument res = openDocuments.get(documentUri);
    	return res;
    }
    
    public static void putDocument(URI documentUri, LspDocument lspDocument) {
    	openDocuments.put(documentUri, lspDocument);
    }
    
    public static void remove(URI documentUri) {
        openDocuments.remove(documentUri);

    }

    
    /// Debug Utility
//    public static LspDocument getDocumentManager(URI documentUri)  {
//    	LspDocument res = openDocuments.get(documentUri);
//    	if(res == null) {
//    		printOpenDocuments("DocumentSet.getDocumentManager");
//    		Util.IERR("No such document: " + documentUri);
//    	}
//    	else LOG.trace("DocumentSet.getDocument: documentUri ==> " + res.getClass());
//    	return res;
//    }
    
    public static void printOpenDocuments(String title) {
//        private static final ConcurrentHashMap<String, LspDocument> openDocuments = new ConcurrentHashMap<>();
    	Util.println(title + ": =========== Open Documents:");
        for (URI key : openDocuments.keySet()) {
            Util.println(key.toString());
        }
    }
    

}
