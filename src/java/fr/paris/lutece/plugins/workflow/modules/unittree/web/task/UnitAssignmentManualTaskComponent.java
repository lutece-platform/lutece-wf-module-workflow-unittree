/*
 * Copyright (c) 2002-2021, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.unittree.web.task;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.plugins.unittree.exception.AssignmentNotPossibleException;
import fr.paris.lutece.plugins.unittree.service.selection.ITaskFormHandler;
import fr.paris.lutece.plugins.unittree.service.selection.IUnitSelection;
import fr.paris.lutece.plugins.workflow.modules.unittree.business.assignment.task.config.TaskUnitAssignmentConfig;
import fr.paris.lutece.plugins.workflow.modules.unittree.service.task.AbstractTaskUnitAssignment;
import fr.paris.lutece.plugins.workflow.modules.unittree.service.task.selection.UnitSelectionService;
import fr.paris.lutece.plugins.workflowcore.business.task.ITaskType;
import fr.paris.lutece.plugins.workflowcore.service.config.ITaskConfigService;
import fr.paris.lutece.plugins.workflowcore.service.task.ITask;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.html.HtmlTemplate;

/**
 * This class is a task component for the {@link fr.paris.lutece.plugins.workflow.modules.unittree.service.task.TaskUnitAssignmentManual
 * TaskUnitAssignmentManual} class
 *
 */
@ApplicationScoped
@Named( "workflow-unittree.unitAssignmentManualTaskComponent" )
public class UnitAssignmentManualTaskComponent extends AbstractUnitAssignmentTaskComponent
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // Markers
    private static final String MARK_UNIT_SELECTION_LIST = "list_unit_selection";
    private static final String MARK_UNIT_SELECTION_FORM_LIST = "list_unit_selection_form";

    // Templates
    private static final String TEMPLATE_CONFIG_UNIT_SELECTION = "admin/plugins/workflow/modules/unittree/task_unit_assignment_manual_config_unit_selection.html";
    private static final String TEMPLATE_TASK_FORM = "admin/plugins/workflow/modules/unittree/task_unit_assignment_manual_form.html";

    // Messages
    private static final String MESSAGE_NO_TARGET_UNIT = "module.workflow.unittree.task_unit_assignment.message.noTargetUnit";

    @Inject
    public UnitAssignmentManualTaskComponent( @Named( "workflow-unittree.taskTypeUnitAssignmentManual" ) ITaskType taskType, 
    		                                  @Named( "workflow-unittree.taskUnitAssignmentConfigService" ) ITaskConfigService taskConfigService )
    {
        setTaskType( taskType );
        setTaskConfigService( taskConfigService );
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * Refuses the action, before the workflow processes it, when the unit the agent chose cannot be the target unit: no assignment mode or no unit
     * chosen, removed unit, or unit not allowed for the assignment type. The agent gets a message and the resource keeps its state, with no history.
     * </p>
     * <p>
     * Only the manual task is checked here: its target unit comes from the agent's choice. The target unit of the automatic task can depend on the
     * changes made by the previous tasks of the action, so it is checked when the task is processed, which refuses the action too.
     * </p>
     */
    @Override
    public String doValidateTask( int nIdResource, String strResourceType, HttpServletRequest request, Locale locale, ITask task )
    {
        if ( task instanceof AbstractTaskUnitAssignment taskUnitAssignment )
        {
            try
            {
                taskUnitAssignment.findTargetUnit( nIdResource, strResourceType, request );
            }
            catch( AssignmentNotPossibleException e )
            {
                LOGGER.info( "Unit assignment refused for the resource {} of type {} by the task {}: {}", nIdResource, strResourceType, task.getId( ),
                        e.getMessage( ) );

                return AdminMessageService.getMessageUrl( request, MESSAGE_NO_TARGET_UNIT, AdminMessage.TYPE_STOP );
            }
        }

        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getDisplayTaskForm( int nIdResource, String strResourceType, HttpServletRequest request, Locale locale, ITask task )
    {
        TaskUnitAssignmentConfig config = findConfig( task );
        List<ProcessedUnitSelection> listProcessedUnitSelectionForm = new ArrayList<>( );

        for ( String strUnitSelectionId : config.getUnitSelections( ) )
        {
            IUnitSelection unitSelection = UnitSelectionService.getInstance( ).find( strUnitSelectionId );

            if ( unitSelection != null )
            {
                try
                {
                    ITaskFormHandler taskFormHandler = unitSelection.getTaskFormHandler( );

                    listProcessedUnitSelectionForm.add( new ProcessedUnitSelection( unitSelection.getId( ), taskFormHandler.getTitle( locale ),
                            taskFormHandler.getDisplayedForm( nIdResource, strResourceType, locale, task ) ) );
                }
                catch( AssignmentNotPossibleException e )
                {
                    // This selection is not offered, the others are
                    LOGGER.debug( "Unit selection {} not offered for the resource {} of type {}: {}", strUnitSelectionId, nIdResource, strResourceType, e.getMessage( ) );
                }
            }
        }

        Map<String, Object> model = new HashMap<>( );
        model.put( MARK_UNIT_SELECTION_FORM_LIST, listProcessedUnitSelectionForm );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_TASK_FORM, request.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected String getUnitSelectionForm( HttpServletRequest request, ITask task )
    {
        TaskUnitAssignmentConfig config = findConfig( task );

        ReferenceList listUnitSelections = buildUnitSelectionlist( config.getUnitSelections( ), request.getLocale( ) );

        Map<String, Object> model = new HashMap<>( );
        model.put( MARK_UNIT_SELECTION_LIST, listUnitSelections );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_CONFIG_UNIT_SELECTION, request.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * Builds the unit selection list as a {@code ReferenceList}
     * 
     * @param listUnitSelections
     *            the list containing all the unit selection list
     * @param locale
     *            the locale
     * @return the {@code ReferenceList}
     */
    private ReferenceList buildUnitSelectionlist( List<String> listUnitSelections, Locale locale )
    {
        ReferenceList referenceList = new ReferenceList( );

        for ( IUnitSelection unitSelection : UnitSelectionService.getInstance( ).getUnitSelections( ) )
        {
            if ( !listUnitSelections.contains( unitSelection.getId( ) ) )
            {
                referenceList.addItem( unitSelection.getId( ), unitSelection.getConfigurationHandler( ).getTitle( locale ) );
            }
        }

        return referenceList;
    }
}
