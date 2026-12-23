package simula.lsp;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.stream.Collectors;

import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.TextDocumentContentChangeEvent;

import simula.lsp.builder.SourceTextReader;
import simula.lsp.utilities.Comn;
import simula.lsp.utilities.LOG;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

public class DocumentCash {
    public int documentVersion;
    
    /// A ReentrantReadWriteLock is used around a regular ArrayList<String>.
    /// It lets multiple threads read at the same time,
    /// while giving a single writer exclusive access
    /// so no reader or other writer can touch the list during an update.
    private List<String> lines = new ArrayList<>();
    private final ReadWriteLock rwLock = new ReentrantReadWriteLock(true); // fair ordering
    private final Lock readLock = rwLock.readLock();
    private final Lock writeLock = rwLock.writeLock();

    public DocumentCash(final int documentVersion, final String documentText) {
    	setDocumentText(documentText);
    	if(Option.verbose) Util.println("NEW DocumentCash: DONE: Version: " + documentVersion);
	}

	
	/// Set the content of the opened text document.
	public void setDocumentText(final String documentText) {
		writeLock.lock();
		try {
    		lines = expandText(documentText);
            // Add extra EOF-Mark
    		lines.add(SourceTextReader.EOF_LINE);
//			for(String line:lines) {
//				LOG.trace("LspDocument.setText: Line|" + Comn.printable(line) + '|');
//			}
		} finally {
			writeLock.unlock();
		}
	}

	/// Get the content of the opened text document.
	public String getDocumentText() {
        readLock.lock();
        try {
//			for(String line:lines) {
//				LOG.trace("LspDocument.getText: Line|" + Comn.printable(line) + '|');
//			}
			String documentText = String.join("", lines);
			int endPos = documentText.length() - 1;
		    char lastChar = documentText.charAt(endPos);
		    if(lastChar == (char)SourceTextReader.EOF_MARK)
		    	 return documentText.substring(0, endPos);
		    else return documentText;
        } finally {
            readLock.unlock();
        }
	}
    
    private static List<String> expandText(String text){
    	List<String> lines; // = new ArrayList<String>();
    	// Split source text into lines keeping newline characters
        String[] linesArray = text.split("(?<=\\n)");
        lines = new ArrayList<>(Arrays.asList(linesArray));
//		if(Option.verbose) {
//			Util.println("\nLspDocument.getLines: INPUT Text|" + Comn.printable(text) + '|');
//			int i = 0;
//			for(String line:lines) {
//				Util.println("LspDocument.getLines: line " + (i++) + "|" + Comn.printable(line) + '|');			
//			}
//		}
    	return lines;
    }

    public String getLine(int index) {
        readLock.lock();
        try {
            return lines.get(index);
        } finally {
            readLock.unlock();
        }
    }


    // Return a copy so callers never iterate over the live list unlocked
//    public List<String> snapshot() {
    public List<String> getCurrentDocumentLines() {
        readLock.lock();
        try {
        	return  List.copyOf(this.lines);
        } finally {
            readLock.unlock();
        }
    }
    
    public SourceTextReader getSourceTextReader() {
	    readLock.lock();
	    try {
	    	return new SourceTextReader(List.copyOf(this.lines));
	    } finally {
	        readLock.unlock();
	    }
    }

	/// Applies a list of LSP change events sequentially to the existing source text.
    /// 
    /// @param currentText The current complete source code text.
    /// @param changes     The list of changes sent by the client.
    /// @return The updated source code text.
//    public static List<String> applyChanges(SharedLineList sourceLines, List<TextDocumentContentChangeEvent> changes) {
    public void applyChanges(List<TextDocumentContentChangeEvent> changes) {
    	writeLock.lock();
    	try {
    		for (TextDocumentContentChangeEvent change : changes) {
    			this.applySingleChange(change);
    		}
    	} finally {
    		writeLock.unlock();
    	}
    }

    private static String edChange(TextDocumentContentChangeEvent change) {
    	return Util.edRange(change.getRange()) + ", text=|" + Comn.printable(change.getText() + '|');
    }
    
    private static boolean TRACE_applySingleChange = true;
    private void applySingleChange(TextDocumentContentChangeEvent change) {
    	if(TRACE_applySingleChange) LOG.trace("DocumentTextUpdater.applySingleChange: " + edChange(change));
        // If range is null, it means TextDocumentSyncKind.Full is used.
        // The server must replace the entire content.
        if (change.getRange() == null) {
    		List<String> newLines = change.getText().lines()
                    .map(line -> line.stripTrailing() + "\n")
                    .collect(Collectors.toList());
    		
    		if(TRACE_applySingleChange) {
    			for(String line:newLines) {
    		    	LOG.trace("DocumentTextUpdater.applySingleChange: newLine|" + Comn.printable(line) + '|');			
    			}
    		}
    		
//            return newLines;
        }
		
		if(TRACE_applySingleChange) {
			LOG.trace("\nDocumentTextUpdater.applySingleChange: Text BEFORE Change: ");
			int i = 0;
			for(String line:lines) {
		    	LOG.trace("DocumentTextUpdater.applySingleChange: line " + (i++) + "|" + Comn.printable(line) + '|');			
			}
		}

        // If a range is provided, it is an incremental update.
        Range range = change.getRange();
        int startLine = range.getStart().getLine();
        int startChar = range.getStart().getCharacter();
        int endLine = range.getEnd().getLine();
        int endChar = range.getEnd().getCharacter();
        int nLines = endLine - startLine + 1;
        
        // Head is leading part of first to keep
        String head = lines.get(startLine).substring(0, startChar);
//        String head = lines.get(startLine).substring(0, startChar - 1);
        
        // Tail is tailing part of last line to keep
        String tail = lines.get(endLine).substring(endChar);   
//        String tail = lines.get(endLine).substring(endChar - 1);   
        
        StringBuilder sb = new StringBuilder();
//        sb.append(head).append(change.getText()).append(tail);
//        String chgtext = change.getText().replaceAll("\r\n", "\n");
        String chgtext = change.getText();
        sb.append(head).append(chgtext).append(tail);
        String text = sb.toString();
        
        if(TRACE_applySingleChange) {
	    	LOG.trace("\nDocumentTextUpdater.applySingleChange: head|" + Comn.printable(head) + '|');
	    	LOG.trace("DocumentTextUpdater.applySingleChange: chgt|" + Comn.printable(chgtext) + '|');
	    	LOG.trace("DocumentTextUpdater.applySingleChange: tail|" + Comn.printable(tail) + '|');
	    	LOG.trace("DocumentTextUpdater.applySingleChange: text|" + Comn.printable(text) + "|");
        }
        
        while((nLines--) > 0) {
        	lines.remove(startLine);
        }
		if(TRACE_applySingleChange) {
			LOG.trace("\nDocumentTextUpdater.applySingleChange: Text AFTER REMOVE: ");
			int i = 0;
			for(String line:lines) {
		    	LOG.trace("DocumentTextUpdater.applySingleChange: line " + (i++) + "|" + Comn.printable(line) + '|');			
			}
		}
		List<String> newLines = DocumentCash.expandText(text);
		
		lines.addAll(startLine, newLines);
		
		if(TRACE_applySingleChange) {
			LOG.trace("\nDocumentTextUpdater.applySingleChange: Text AFTER Change: ");
			int i = 0;
			for(String line:lines) {
		    	LOG.trace("DocumentTextUpdater.applySingleChange: line " + (i++) + "|" + Comn.printable(line) + '|');			
			}
		}
		
//        return lines;
    }


	/// Verify that the file referenced by the URI has the same content as the local cash of sourceLines.
	/// @param documentUri URI of file maintained by the Client
	/// @param sourceLines Source lines maintained by this Server
	/// @throws IOException 
//	public static void verifyFileContent(final URI documentUri, List<String> sourceLines) throws IOException {
	public void verifyFileContent(final URI documentUri) throws IOException {
		Path path = Path.of(documentUri);
		String fileText = Files.readString(path);
		List<String> fileLines = DocumentCash.expandText(fileText);
        // Add extra EOF-Mark
		fileLines.add(""+(char)SourceTextReader.EOF_MARK);
		int lng1 = fileLines.size();
		int lng2 = lines.size();
		if(lng1 != lng2) {
			Util.printError("LspDocument.verifyFileContent: VERIFIER FAILED: Internal text(size:"+lng2+") differ from saved text(size:"+lng1+"): different size");
			LOG.trace("\nLspDocument.verifyFileContent: INTERNAL Text: ");
			int i = 0;
			for(String line:lines) {
		    	LOG.trace("LspDocument.didSave: line " + (i++) + "|" + Comn.printable(line) + '|');			
			}
			LOG.trace("\nLspDocument.verifyFileContent: FILE Text: ");
			i = 0;
			for(String line:fileLines) {
		    	LOG.trace("LspDocument.verifyFileContent: line " + (i++) + "|" + Comn.printable(line) + '|');			
			}

		}
		int lng = Math.min(lng1, lng2);
		for(int i = 0; i<lng; i++) {
			String fileLine = fileLines.get(i);
			String SourceLine = lines.get(i);
			if(! SourceLine.equals(fileLine)) {
				int lineNumber = i + 1;
				Util.printError("TokenManager.tokenListVerifyer: VERIFIER FAILED: Internal text differ from saved text on line " + lineNumber);
				Util.printError("Saved File: Text(lng:"+fileLine.length()+"): |" + Comn.printable(fileLine) + '|');
				Util.printError("Internal:   Text(lng:"+SourceLine.length()+"): |" + Comn.printable(SourceLine) + '|');
			}
		}
	}

}
