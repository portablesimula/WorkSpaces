package simula.lsp;

import org.eclipse.lsp4j.DidChangeConfigurationParams;
import org.eclipse.lsp4j.DidChangeWatchedFilesParams;
import org.eclipse.lsp4j.DidChangeWorkspaceFoldersParams;
import org.eclipse.lsp4j.ExecuteCommandParams;
import org.eclipse.lsp4j.services.WorkspaceService;

import simula.lsp.utilities.Util;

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
//        return CompletableFuture.supplyAsync(() -> {
            String command = params.getCommand();
            List<Object> args = params.getArguments();
			Util.println("SimulaWorkspaceService.executeCommand: "+command+": arguments: " + args);
            try {
	            switch (command) {
		            case "simula.command.build":
						DocumentManager.doCoding(args);
						Util.println("SimulaWorkspaceService.executeCommand: "+command+": Return null");
						return CompletableFuture.completedFuture(null);
		            case "simula.command.run":
						DocumentManager.doRun(args);
						Util.println("SimulaWorkspaceService.executeCommand: "+command+": Return null");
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
//        });
    }
    

}
