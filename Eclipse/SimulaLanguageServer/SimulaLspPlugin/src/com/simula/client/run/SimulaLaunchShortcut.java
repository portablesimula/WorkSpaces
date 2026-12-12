package com.simula.client.run;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.jar.JarEntry;
import java.util.jar.JarInputStream;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.FileLocator;
import org.eclipse.core.runtime.IAdaptable;
import org.eclipse.core.runtime.Platform;
import org.eclipse.debug.ui.ILaunchShortcut;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.lsp4j.ExecuteCommandParams;
import org.eclipse.lsp4j.services.WorkspaceService;
import org.eclipse.ui.IEditorPart;
import org.osgi.framework.Bundle;

import com.simula.client.DEF;
import com.simula.client.Option;
import com.simula.client.SimulaPluginActivator;
import com.simula.client.SimulaStreamConnectionProvider;
import com.simula.dap.SimulaDapClient;


public class SimulaLaunchShortcut implements ILaunchShortcut {

	@Override
    public void launch(ISelection selection, String mode) {
    	IO.println("SimulaLaunchShortcut.launch:" + mode + ", selection: " + selection);
        if (selection instanceof IStructuredSelection) {
            Object element = ((IStructuredSelection) selection).getFirstElement();
            IFile file = null;
            
            // Adapt the selection to an IFile
            if (element instanceof IFile)
                file = (IFile) element;
            else if (element instanceof IAdaptable)
                file = ((IAdaptable) element).getAdapter(IFile.class);
            
            if (file != null) launchFile(file, mode);
        }
    }

    @Override
    public void launch(IEditorPart editor, String mode) {
    	IO.println("SimulaLaunchShortcut.launch:" + mode + ", editor: " + editor);
        IFile file = editor.getEditorInput().getAdapter(IFile.class);
        if (file != null) {
            launchFile(file, mode);
        }
    }

    private void launchFile(IFile file, String mode) {
    	try {
    		if(Option.simulaRtsLib == null) unpackRuntimeSystemToWorkspace();
    		IO.println("SimulaLaunchShortcut.launchFile: simulaRtsLib=" + Option.simulaRtsLib);
    		
    		IO.println("SimulaLaunchShortcut.launchFile: " + file);
    		IO.println("SimulaLaunchShortcut.launchFile: mode: " + mode);
            
            // NOTE: To ensure correct URI: Eg.g  file:///
            //       By converting the URI into a Path object and then back into a URI,
            //       Java will automatically format it according to the applicable standard (file:/// on Windows/Unix).
            URI documentUri = java.nio.file.Path.of(file.getLocationURI()).toUri();
            IO.println("SimulaLaunchShortcut.launchFile: documentUri: " + documentUri);

            System.err.println("SimulaLaunchShortcut.launchFile: DETTE MÅ RETTES/IMPLEMENTERES SEINERE: ");
            doCodeGeneration(documentUri);
            
            if(mode.equals("debug")) {
            	SimulaDapClient simulaDapClient = new SimulaDapClient();
            	simulaDapClient.launchSimulaDAP(documentUri);
            } else {
            	doRunGeneratedJar(documentUri);
            }
    	} catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    public static void doCodeGeneration(URI documentUri) {
        IO.println("SimulaLaunchShortcut:doCodeGeneration: " + documentUri);
        List<Object> arg = new ArrayList<>(); 
        arg.add("-documentUri"); arg.add(documentUri.toString()); 
        arg.add("-simulaRtsLib"); arg.add(Option.simulaRtsLib);
    	IPreferenceStore preferenceStore = SimulaPluginActivator.getDefault().getPreferenceStore();
    	if(preferenceStore.getBoolean(DEF.P_VERBOSE))       arg.add("-verbose");
//    	if(preferenceStore.getBoolean(DEF.P_NOPOPUP))       arg.add("-noPopup");
    	
    	// Java Coder Options
//    	public static final String  P_TRACE_CODING = "-trace-coding";         // Only when .java output
//    	public static final String  P_GNERATE_LINE_CALLS = "-generate-line-calls";   // Only when .java output

    	// Byte code engineering Options
//    	public static final String  P_TRACE_BYTECODE_OUTPUT = "-trace-bytecode-output";
//    	public static final String  P_LIST_REPAIRED_INSTRUCTION_LIST = "-list-repaired-instruction-list";
//    	public static final String  P_TRACE_REPAIRING = "-trace-repairing";
//    	public static final String  P_LIST_INPUT_INSTRUCTION_LIST = "-list-input-instructuion-list";
//    	public static final String  P_TRACE_REPAIRING_INPUT = "-trace-repairing-input";
//    	public static final String  P_TRACE_REPAIRING_OUTPUT = "-trace-repairing-output";

    	runSimulaCommand("simula.command.coder", arg, true);
    }   
    
    
    public static void doRunGeneratedJar(URI documentUri) {
        IO.println("SimulaLaunchShortcut.doRunGeneratedJar: " + documentUri);
        List<Object> arg = new ArrayList<>(); 
        arg.add("-documentUri"); arg.add(documentUri.toString()); 
    	IPreferenceStore preferenceStore = SimulaPluginActivator.getDefault().getPreferenceStore();
    	if(preferenceStore.getBoolean(DEF.P_RTS_VERBOSE))       arg.add("-verbose");
    	if(preferenceStore.getBoolean(DEF.P_RTS_NOPOPUP))       arg.add("-noPopup");
    	if(preferenceStore.getBoolean(DEF.P_RTS_BLOCK_TRACING)) arg.add("-blockTracing");
    	if(preferenceStore.getBoolean(DEF.P_RTS_GOTO_TRACING))  arg.add("-gotoTracing");
    	if(preferenceStore.getBoolean(DEF.P_RTS_QPS_TRACING))   arg.add("-qpsTracing");
    	if(preferenceStore.getBoolean(DEF.P_RTS_SML_TRACING))   arg.add("-smlTracing");
    	String userDir = preferenceStore.getString(DEF.P_RTS_RUNTIME_USER_DIR);
    	if(userDir != null && userDir.length() > 0) { arg.add("-userDir"); arg.add(userDir); }
    	SimulaLaunchShortcut.runSimulaCommand("simula.command.run", arg, false);
    }   

    public static void runSimulaCommand(String commandId, List<Object> arg, boolean join) {
    	WorkspaceService workspaceService = SimulaStreamConnectionProvider.getWorkspaceService();
    	ExecuteCommandParams params = new ExecuteCommandParams(commandId, arg);
        IO.println("SimulaLaunchShortcut.runSimulaCommand: join="+join + "  " + params);

    	if(join) {
			try {
	    		CompletableFuture<Object> future = workspaceService.executeCommand(params);
				// 2. Block and wait for completion (always use a timeout in production)
				Object response = future.get(10, TimeUnit.SECONDS);    		
    			System.out.println("SimulaDapClient.runSimulaCommand(1): result: " + response);
			} catch (InterruptedException | TimeoutException | ExecutionException e) {
				e.printStackTrace();
			}
    	} else {
    		CompletableFuture<Object> future = workspaceService.executeCommand(params);
    		future.thenAccept(response -> {
    			// Handle the response returned by your Simula server
    			System.out.println("SimulaDapClient.runSimulaCommand(2): result: " + response);
    		});
    	}
    }

	private void unpackRuntimeSystemToWorkspace() throws IOException {
    	IO.println("SimulaLaunchShortcut.copyRuntimeSystem: BEGIN");
    	
    	IWorkspace workspace = ResourcesPlugin.getWorkspace();
    	File workspaceDirectory = workspace.getRoot().getLocation().toFile();
    	String workspacePath = workspaceDirectory.getAbsolutePath() + "/rts";
    	IO.println("SimulaLaunchShortcut.copyRuntimeSystem: workspacePath=" + workspacePath);
    	
    	String resourcePath = "server/SimulaRuntimeSystem.jar";
    	java.nio.file.Path targetOsDir = java.nio.file.Path.of(workspacePath);
    	unpackJarFromResource(DEF.SIMULA_PLUGIN_ID, resourcePath, targetOsDir);
    	
    	Option.simulaRtsLib = workspacePath;
   	}

    /**
     * Unpacks a JAR file from plugin resources into a target OS directory.
     * 
     * @param pluginId The Symbolic Name of your plugin (e.g., "org.simula.plugin")
     * @param resourcePath Path inside the plugin (e.g., "resources/my-compiler.jar")
     * @param targetOsPath The destination OS directory
     */
    public static void unpackJarFromResource(String pluginId, String resourcePath, Path targetOsPath) throws IOException {
        Bundle bundle = Platform.getBundle(pluginId);
        if (bundle == null) {
            throw new IOException("Could not find bundle: " + pluginId);
        }

        // 1. Resolve the internal bundle URL
        URL bundleUrl = bundle.getEntry(resourcePath);
        if (bundleUrl == null) {
            throw new IOException("Resource not found at: " + resourcePath);
        }

        // 2. Convert OSGi 'bundleentry://' or 'bundleresource://' URL to a usable stream
        URL fileUrl = FileLocator.toFileURL(bundleUrl);
        
        // 3. Read the resource stream as a JAR
        File targetOsDir = targetOsPath.toFile();
        try (InputStream is = fileUrl.openStream();
             JarInputStream jis = new JarInputStream(is)) {
            
            if (!targetOsDir.exists()) {
                targetOsDir.mkdirs();
            }

            JarEntry entry;
            while ((entry = jis.getNextJarEntry()) != null) {
                File outputFile = new File(targetOsDir, entry.getName());
                
                if (entry.isDirectory()) {
                    outputFile.mkdirs();
                } else {
                    // Create parent directories if they don't exist yet
                    File parent = outputFile.getParentFile();
                    if (parent != null && !parent.exists()) {
                        parent.mkdirs();
                    }
                    
                    // Stream the individual file out to the OS filesystem
                    Files.copy(jis, outputFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                jis.closeEntry();
            }
        }
    }

//	private void copyRuntimeSystemToWorkspace() throws IOException {
//    	IO.println("SimulaLaunchShortcut.copyRuntimeSystem: BEGIN");
//    	
//    	IWorkspace workspace = ResourcesPlugin.getWorkspace();
//    	File workspaceDirectory = workspace.getRoot().getLocation().toFile();
//    	String workspacePath = workspaceDirectory.getAbsolutePath();
//    	IO.println("SimulaLaunchShortcut.copyRuntimeSystem: workspacePath=" + workspacePath);
//    	
//    	String resourcePath = "server/SimulaRuntimeSystem.jar";
//    	java.nio.file.Path targetOsDir = java.nio.file.Path.of(workspacePath);
//    	String targetFileName = "SimulaRuntimeSystem.jar";
//    	copyResourceToOsDirectory(resourcePath, targetOsDir, targetFileName);
//    	
//    	Option.simulaRtsLib = workspacePath + '/' + targetFileName;
//   	}
//
//    /**
//     * Copies a file embedded in the plugin's resources to an external OS directory.
//     * 
//     * @param resourcePath The path relative to the plugin root (e.g., "resources/templates/simula_main.sim")
//     * @param targetOsDir  The absolute path to the destination OS directory (e.g., "C:/Users/Name/Documents")
//     * @param targetFileName The desired name of the file in the target directory
//     * @throws IOException If the stream cannot be read or written
//     */
//    public static void copyResourceToOsDirectory(String resourcePath, java.nio.file.Path targetOsDir, String targetFileName) throws IOException {
//        // 1. Grab your specific Simula plugin bundle using its unique symbolic ID
//        Bundle bundle = Platform.getBundle(DEF.SIMULA_PLUGIN_ID);
//        if (bundle == null) {
//            throw new IOException("Simula plugin bundle could not be found.");
//        }
//
//        // 2. Open an input stream directly through OSGi's FileLocator
//        // This abstracts away whether your plugin is a directory or a compressed JAR
//        try (InputStream in = FileLocator.openStream(bundle, new Path(resourcePath), false)) {
//            
//            // 3. Ensure the target OS directory exists
//            if (!Files.exists(targetOsDir)) {
//                Files.createDirectories(targetOsDir);
//            }
//
//            // 4. Resolve the complete absolute file path and copy
//            java.nio.file.Path destinationFile = targetOsDir.resolve(targetFileName);
//            Files.copy(in, destinationFile, StandardCopyOption.REPLACE_EXISTING);
//        }
//    }

}
