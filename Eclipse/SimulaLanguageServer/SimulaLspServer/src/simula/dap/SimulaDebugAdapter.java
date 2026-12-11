package simula.dap;

import org.eclipse.lsp4j.debug.*;
import org.eclipse.lsp4j.debug.services.IDebugProtocolClient;
import org.eclipse.lsp4j.debug.services.IDebugProtocolServer;
import org.eclipse.lsp4j.jsonrpc.ResponseErrorException;
import org.eclipse.lsp4j.jsonrpc.messages.ResponseError;
import org.eclipse.lsp4j.jsonrpc.messages.ResponseErrorCode;

import simula.lsp.utilities.LOG;
import simula.lsp.utilities.Util;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/// DAP follows a strict initialization handshake:
///  initialize → launch/attach → wait for initialized event → setBreakpoints → configurationDone.
public class SimulaDebugAdapter implements IDebugProtocolServer {
    
    private IDebugProtocolClient clientProxy;

    /**
     * Connects the remote debug clientProxy proxy to this server.
     */
    public void connect(IDebugProtocolClient clientProxy) {
        this.clientProxy = clientProxy;
        LOG.trace("SimulaDebugAdapter.connect: " + clientProxy);
    }
    
    boolean TEST1 = true;

    @Override
    public CompletableFuture<Capabilities> initialize(InitializeRequestArguments args) {
//		LOG.trace("SimulaDebugAdapter.initialize: " + args);
        Util.println("SimulaDebugAdapter.initialize: " + args);
        Capabilities capabilities = new Capabilities();
        // Tell the clientProxy what features your Simula debugger supports
        capabilities.setSupportsConfigurationDoneRequest(true);
        capabilities.setSupportsFunctionBreakpoints(false);
        capabilities.setSupportsConditionalBreakpoints(true);
//		capabilities.setSupportsEvaluateForHovers(true);
        
        // Notify the clientProxy that initialization is complete and it can send breakpoints
        CompletableFuture.runAsync(() -> {
            if (clientProxy != null) {
                clientProxy.initialized();
            }
        });        	
//		LOG.trace("SimulaDebugAdapter.initialize: capabilities: " + capabilities);
        Util.println("SimulaDebugAdapter.initialize: capabilities: " + capabilities);
        return CompletableFuture.completedFuture(capabilities);
    }

    
    @Override
    public CompletableFuture<Void> launch(java.util.Map<String, Object> args) {
//		LOG.trace("SimulaDebugAdapter.launch: " + args);
        Util.println("SimulaDebugAdapter.launch: " + args);
//        try {
	    	RunDebugManager.launch(args);
	        Util.println("SimulaDebugAdapter.launch: FINISHED: " + args);
	        return CompletableFuture.completedFuture(null);
//        } catch(Exception e) {
////        	Message errorMessage = new Message();
////        	errorMessage.setId(1001);
////        	errorMessage.setFormat("Could not find executable at '{path}'.");
////        	errorMessage.setVariables(Map.of("path", "/usr/local/bin/myapp"));
////        	errorMessage.setShowUser(true);
////
////        	ResponseError responseError = new ResponseError(ResponseErrorCode.InternalError, "Launch failed", errorMessage);
////        	return CompletableFuture.failedFuture(new ResponseErrorException(responseError));
//        	
//            ResponseError error = new ResponseError();
//            error.setCode(ResponseErrorCode.RequestFailed); // Or a custom integer code
//            error.setMessage("SimulaDebugAdapter.launch failed: " + e.getMessage());
//            error.setData(e.getClass().getName()); // Optional additional details
//
////            throw new ResponseErrorException(error);
//        	return CompletableFuture.failedFuture(new ResponseErrorException(error));
//
//        }
    }
    
    
    @Override
    public CompletableFuture<SetBreakpointsResponse> setBreakpoints(SetBreakpointsArguments args) {
        Util.println("SimulaDebugAdapter.setBreakpoints: " + args);
        SetBreakpointsResponse response = new SetBreakpointsResponse();
        // Map Eclipse UI/Client breakpoints to your Simula runtime engine
        Breakpoint[] confirmedBreakpoints = new Breakpoint[args.getBreakpoints().length];
        
        // ... build your breakpoint mapping logic ...
        for (int i = 0; i < args.getBreakpoints().length; i++) {
            Breakpoint bp = new Breakpoint();
            bp.setVerified(true);
            bp.setLine(args.getBreakpoints()[i].getLine());
            confirmedBreakpoints[i] = bp;
        }
        
        response.setBreakpoints(confirmedBreakpoints);
        Util.println("SimulaDebugAdapter.setBreakpoints: FINISHED: " + response);
        return CompletableFuture.completedFuture(response);
    }
    
    
    @Override
    public CompletableFuture<Void> configurationDone(ConfigurationDoneArguments args) {
        Util.println("SimulaDebugAdapter.configurationDone: " + args);
        // Signals that configuration is complete. Resume your Simula target process.
        return CompletableFuture.completedFuture(null);
    }

    
    @Override
    public CompletableFuture<ContinueResponse> continue_(ContinueArguments args) {
        Util.println("SimulaDebugAdapter.continue: " + args);
        ContinueResponse response = new ContinueResponse();
        response.setAllThreadsContinued(true);
        return CompletableFuture.completedFuture(response);
    }

    
    @Override
    public CompletableFuture<Void> disconnect(DisconnectArguments args) {
        Util.println("SimulaDebugAdapter.disconnect: " + args);
        // Terminate or detach from your Simula runtime execution environment
        // Clean up debugger resources and terminate target if needed
        return CompletableFuture.completedFuture(null);
    }
    
    // Implement remaining mandatory DAP steps (threads, stackTrace, scopes, variables, continue, next, etc.)
}
