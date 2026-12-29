/// (CC) This work is licensed under a Creative Commons
/// Attribution 4.0 International License.
/// 
/// You find a copy of the License on the following
/// page: https://creativecommons.org/licenses/by/4.0/
package simula.lsp.syntaxClass;

import java.io.IOException;

import simula.lsp.builder.AttributeInputStream;
import simula.lsp.builder.AttributeOutputStream;
import simula.lsp.builder.token.Identifier;
import simula.lsp.builder.token.LexTokenRange;
import simula.lsp.syntaxClass.declaration.ClassDeclaration;
import simula.lsp.syntaxClass.declaration.Declaration;
import simula.lsp.syntaxClass.declaration.VirtualSpecification;
import simula.lsp.utilities.Meaning;
import simula.lsp.utilities.ObjectKind;
import simula.lsp.utilities.Util;

/// Protected Specification.
/// <pre>
/// Syntax: 
///     protection-specification
///         = hidden identifier-list
///         | protected identifier-list
///         | hidden protected identifier-list
///         | protected hidden identifier-list
/// </pre>
/// Link to GitHub: <a href=
/// "https://github.com/portablesimula/WorkSpaces/blob/main/Eclipse/SimulaProjects/Simula/src/simula/compiler/syntaxClass/ProtectedSpecification.java"><b>Source File</b></a>.
/// 
/// @author Øystein Myhre Andersen
public final class ProtectedSpecification extends SyntaxElement {
	
	/// The protected identifier.
	public Identifier identifier;
	
	/// The owner.
	public ClassDeclaration definedIn;
	
	/// Set during doChecking.
    HiddenSpecification hiddenBy;

    /// Create a new ProtectedSpecification.
    /// @param definedIn the class it is defined in
    /// @param identifier the protected identifier
	public ProtectedSpecification(final ClassDeclaration definedIn,final Identifier identifier, final LexTokenRange tokenRange) {
		this.definedIn = definedIn;
		this.identifier = identifier;
		this.tokenRange.setRange(tokenRange);
	}
	
	/// Returns the Attribute being Protected.
	/// @return the Attribute being Protected
	private Declaration getAttribute() {
		Meaning meaning = definedIn.findRemoteAttributeMeaning(identifier);
		return (meaning == null)? null : meaning.declaredAs;
	}
	
	/// Returns the virtual specification or null.
	/// 
	/// The Attribute being Protected may be Virtual.
	/// @return the virtual specification or null
	private VirtualSpecification getVirtualSpecification() {
		return(definedIn.searchVirtualSpecList(identifier));
	}
	
	// ***********************************************************************************************
	// *** Utility: doChecking -- Called from ClassDeclaration.checkProtectedList
	// ***********************************************************************************************
	/// Perform semantic checking.
	@Override
	public void doChecking() {
		Declaration attribute = getAttribute();
		if(attribute == null) {
			Util.diagnosticError(this, "No Attribute " + identifier.value + " match 'protected' specification");
		} else {
			attribute.isProtected = this;
			VirtualSpecification virtSpec=VirtualSpecification.getVirtualSpecification(attribute);
//			Util.println("ProtectedSpecification.doChecking: virtSpec: " + virtSpec);
			if(virtSpec != null) {
				if( this.definedIn != attribute.declaredIn)
					Util.diagnosticError(this, "A virtual attribute may only be specified protected in the class heading in which the virtual specification occurs.");
			}
			// Virtual specification together with Attribute definition.
			VirtualSpecification vir=getVirtualSpecification();
			if(vir!=null) vir.isProtected=this;
		}
	}


	@Override
	public void printTree(final int indent) {
		Util.println(SyntaxElement.edIndent(indent)+this.getClass().getSimpleName()+"    "+this);
	}

	@Override
	public String toString()
	{ StringBuilder s=new StringBuilder();
	  s.append("Protected ").append(identifier.value);
	  s.append("[ Defined in ");
	  s.append((definedIn!=null)?definedIn.identifier:"UNKNOWN");
	  if(hiddenBy!=null) {
		  s.append(", Hidden by ").append(hiddenBy.identifier.value);
		  s.append(" defined in ");
		  s.append((hiddenBy.definedIn!=null)?hiddenBy.definedIn.identifier:"MISSING");
	  }
	  s.append("]");
	  return(s.toString());
	}


	// ***********************************************************************************************
	// *** Attribute File I/O
	// ***********************************************************************************************
	/// Default constructor used by Attribute File I/O
	private ProtectedSpecification() {
//		super(lspDocument);
		this.tokenRange.owner = null;
	}
	
	@Override
	public void writeObject(AttributeOutputStream oupt) throws IOException {
		Util.TRACE_OUTPUT("writeProtectedSpecification: " + identifier.value);
		oupt.writeKind(ObjectKind.ProtectedSpecification);
		oupt.writeShort(OBJECT_SEQU);
		// *** SyntaxElement
		
		// *** ProtectedSpecification
		oupt.writeIdentifier(identifier);
		oupt.writeObj(definedIn);
	}

	/// Read and return a ProtectedSpecification object.
	/// @param inpt the AttributeInputStream to read from
	/// @return the object read from the stream.
	/// @throws IOException if something went wrong.
	public static ProtectedSpecification readObject(final AttributeInputStream inpt) throws IOException {
		ProtectedSpecification spec = new ProtectedSpecification();
		spec.OBJECT_SEQU = inpt.readSEQU(spec);
		// *** SyntaxElement
		
		// *** ProtectedSpecification
		spec.identifier = inpt.readIdentifier();
		spec.definedIn = (ClassDeclaration) inpt.readObj();
		Util.TRACE_INPUT("ProtectedSpecification: " + spec.identifier.value);
		return(spec);
	}

}
