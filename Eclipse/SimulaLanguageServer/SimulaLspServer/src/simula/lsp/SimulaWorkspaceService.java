package simula.lsp;

import org.eclipse.lsp4j.DidChangeConfigurationParams;
import org.eclipse.lsp4j.DidChangeWatchedFilesParams;
import org.eclipse.lsp4j.DidChangeWorkspaceFoldersParams;
import org.eclipse.lsp4j.ExecuteCommandParams;
import org.eclipse.lsp4j.services.WorkspaceService;

import com.google.gson.JsonPrimitive;

import simula.lsp.coder.SimulaCoder;
import simula.lsp.exec.SimulaExecutor;
import simula.lsp.utilities.LOG;
import simula.lsp.utilities.Option;
import simula.lsp.utilities.Util;

import java.io.File;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class SimulaWorkspaceService implements WorkspaceService {

    /// Triggered when settings change in the client/IDE
    /// 
	/// If a user updates settings inside their IDE while the server is active,
	/// the client pushes a	workspace/didChangeConfiguration notification to
	/// the server containing the newly changed settings payload.
	/// 
	/// [1] (https://github.com/eclipse-jdtls/eclipse.jdt.ls/issues/3108),
	/// [2] (https://microsoft.github.io/language-server-protocol/specifications/lsp/3.17/specification/)
	@Override
    public void didChangeConfiguration(DidChangeConfigurationParams params) {
        // Extract the modified settings map or object
        Object updatedSettings = params.getSettings();
        
        // Update server behaviors dynamically
//        applyNewSettings(updatedSettings);
    }

    // Triggered when files watched by the client are modified/deleted/created
    @Override
    public void didChangeWatchedFiles(DidChangeWatchedFilesParams params) {
        // e.g., Clear build caches or re-index your workspace
        params.getChanges().forEach(fileEvent -> {
            String uri = fileEvent.getUri();
            // Handle fileEvent.getType() (Created, Changed, Deleted)
        });
    }

    // Triggered when a workspace folder is added or removed (multi-root workspaces)
    @Override
    public void didChangeWorkspaceFolders(DidChangeWorkspaceFoldersParams params) {
        // Handle added and removed folders
        params.getEvent().getAdded().forEach(folder -> { /* Index folder */ });
        params.getEvent().getRemoved().forEach(folder -> { /* Clean up folder */ });
    }

    // Handles execution of custom server commands triggered by the client
    @Override
    public CompletableFuture<Object> executeCommand(ExecuteCommandParams params) {
    	String command = params.getCommand();
    	List<Object> args = params.getArguments();
    	Util.println("SimulaWorkspaceService.executeCommand: "+command+": arguments: " + args);
    	try {
    		switch (command) {
	    		case "simula.command.coder":
	    			SimulaWorkspaceService.doCoding(args);
	    			Util.println("SimulaWorkspaceService.executeCommand: "+command+": Return null");
	    			return CompletableFuture.completedFuture(null);
	    		case "simula.command.run":
	    			SimulaWorkspaceService.doRun(args);
	    			return CompletableFuture.completedFuture(null);
	    		default:
	    			Util.println("SimulaWorkspaceService.executeCommand: "+command+": Default: Return ERROR");
	    			return CompletableFuture.failedFuture(
	    					new UnsupportedOperationException("Unknown command: " + command) );
    		}
    	} catch (URISyntaxException e) {
    		Util.println("SimulaWorkspaceService.executeCommand: "+command+": Exception: Return " + e);
    		return CompletableFuture.failedFuture(
    				new UnsupportedOperationException("Unknown command: " + command + " got " + e) );
    	}
    }

	/// Called from: SimulaWorkspaceService.executeCommand
	private static void doRun(List<Object> args) throws URISyntaxException {
		Util.println("\n\n\nSimulaWorkspaceService.doRun: " + args);	
		URI documentUri = new URI(((JsonPrimitive) args.get(1)).getAsString());
		Util.println("SimulaWorkspaceService.doRun: documentUri=" + documentUri);
    	DocumentManager documentManager = DocumentManager.getDocumentManager(documentUri);
    	SimulaExecutor.doRunGenerateJarfile(documentManager, args, false);
	}
    
	private static void doCoding(List<Object> args) throws URISyntaxException {
		Util.println("\n\n\nSimulaWorkspaceService.doCoding: " + args);
		
		URI documentUri = new URI(((JsonPrimitive) args.get(1)).getAsString());
//		URI documentUri = new URI(args.get(1).toString());
		Util.println("SimulaWorkspaceService.doCoding: documentUri=" + documentUri);
    	DocumentManager documentManager = DocumentManager.getDocumentManager(documentUri);

		// Parse remaining command line arguments.
    	String simulaRtsLib = "UNDEFINED_RTS_LIB";
		for(int i=2;i<args.size();i++) {
			String key = ((JsonPrimitive) args.get(i)).getAsString();
//			String key = args.get(i).toString();
            switch(key) {
            	case "-simulaRtsLib": simulaRtsLib = ((JsonPrimitive) args.get(++i)).getAsString(); break;
//	            case "-simulaRtsLib": simulaRtsLib = args.get(++i).toString(); break;
	        	
	        	// Java Coder Options
	            case "-traceCoding":       Option.coder.TRACE_CODING = true; break;  // Only when .java output
	            case "-generateLineCalls": Option.coder.GNERATE_LINE_CALLS = true; break;  // Only when .java output

	        	// Byte code engineering Options
	            case "-traceBytecodeOutput": Option.coder.TRACE_BYTECODE_OUTPUT = true; break;
				case "-listRepairedInstructionList": Option.coder.LIST_REPAIRED_INSTRUCTION_LIST = true; break;
				case "-traceRrepairing": Option.coder.TRACE_REPAIRING = true; break;
				case "-listInputInstructuionList": Option.coder.LIST_INPUT_INSTRUCTION_LIST = true; break;
				case "-traceRepairingInput": Option.coder.TRACE_REPAIRING_INPUT = true; break;
				case "-traceRepairingOutput": Option.coder.TRACE_REPAIRING_OUTPUT = true; break;

	            default: Util.println("SimulaWorkspaceService.doCoding: Unknown option: " + key);
            }
		}
        
        File sourceFileDir = documentManager.sourceFileDir;
        SimulaCoder.RTOption_USER_DIR = sourceFileDir.getAbsolutePath();
        
        LOG.info("SimulaWorkspaceService.doCoding: DETTE MÅ FORSTÅS OG IMPLEMENTERES");
//        LOG.info("SimulaWorkspaceService.doCoding: programPath: " + programPath);
        LOG.info("SimulaWorkspaceService.doCoding: documentUri:   " + documentUri);
        LOG.info("SimulaWorkspaceService.doCoding: simulaRtsLib:  " + simulaRtsLib);
        LOG.info("SimulaWorkspaceService.doCoding: sourceFileDir: " + sourceFileDir);
        
        DocumentManager.simulaRtsLib = new File(simulaRtsLib);
        LOG.info("SimulaWorkspaceService.doCoding: DocumentManager.simulaRtsLib: " + DocumentManager.simulaRtsLib);

//        documentManager.doCodingAndGenerateJarfile();
//    	SimulaBuilder simBuilder = documentManager.doBuilding();
//		Util.println("RunDebugManager.doCodeAndGenerateJarfile: simBuilder DONE: nErrors=" + simBuilder.nErrors);
//    	if(simBuilder.nErrors != 0)
//    		Util.IERR("Can't generate code due to " + simBuilder.nErrors + " errors.");
    	
    	SimulaCoder simCoder = documentManager.doCoding();
		Util.println("SimulaWorkspaceService.doCoding: simCoder DONE: nErrors=" + simCoder.nErrors);
    	if(simCoder.nErrors != 0)
    		Util.IERR("Can't run due to " + simCoder.nErrors + " errors.");
	}


}
