/**
 * 处理拖拽上传
 */
var isDragOver = false;
var fileNumber = -1;
var fileNumberPex = "zyFileUpload_";
var currUploadfile = {};

var uploadQueue = [];
var isUploading = false;

var XHR;
try { 
    XHR = new XMLHttpRequest(); 
} catch(e) {}

(function(isSupportFileUpload) {
    
    if (!isSupportFileUpload) {
        $("#drag tbody tr:last-child td span").html('您的浏览器不支持拖拽上传');
        return;
    } else {
        $("#drag tbody tr:last-child td span").html('请将图书或字体拖拽至此即可上传');
    }

    addEvent();
    
    function addEvent() {
        var click = document.getElementById('click');
        var clickH5 = document.getElementById('click_h5');
        var dropArea = document.getElementById('drag');
        
        if (click) {
            click.addEventListener('change', handleDrop, false);
        }
        if (clickH5) {
            clickH5.addEventListener('change', handleDropH5, false);
        }
        if (dropArea) {
            dropArea.addEventListener('dragover', handleDragOver, false);
            dropArea.addEventListener('dragleave', handleDragLeave, false);
            dropArea.addEventListener('drop', handleDrop, false);
        }
    }

    /**
     * PC端文件处理
     */
    function handleDrop(evt) {
        evt.stopPropagation();
        evt.preventDefault();

        $('#drag').removeClass('active');
        isDragOver = false;

        var files = [];
        if (evt.target && evt.target.files) {
            files = evt.target.files;
        } else if (evt.dataTransfer && evt.dataTransfer.files) {
            files = evt.dataTransfer.files;
        }

        processFiles(files, false);

        // 清空input
        if (document.getElementById('click')) {
            document.getElementById('click').value = '';
        }
    }

    /**
     * H5端文件处理
     */
    function handleDropH5(evt) {
        evt.stopPropagation();
        evt.preventDefault();

        var files = evt.target.files || [];
        processFiles(files, true);

        // 清空input
        if (document.getElementById('click_h5')) {
            document.getElementById('click_h5').value = '';
        }
    }

    /**
     * 处理文件
     */
    function processFiles(files, isH5) {
        var errorMsgs = [];
        var len = files.length;

        for (var i = 0; i < len; i++) {
            fileNumber++;
            var file = files[i];
            var msg = checkFile(file);

            if (!msg) {
                file.id = fileNumberPex + fileNumber;
                filesUpload.push(file);
                uploadQueue.push(file);
                
                if (isH5) {
                    fileQueuedH5(file);
                } else {
                    fileQueuedPC(file, 1);
                }
            } else {
                errorMsgs.push(msg);
            }
        }

        if (errorMsgs.length > 0) {
            if (len === 1) {
                alert(errorMsgs[0]);
            } else {
                alert("你选择了" + len + "个文件，只能上传" + (len - errorMsgs.length) + "个文件。\n请选择可支持文件格式且文件名不能重复。");
            }
        }

        // 开始上传
        if (!isUploading && uploadQueue.length > 0) {
            uploadFiles(uploadQueue.shift());
        }
    }

    /**
     * H5端添加文件到列表
     */
    function fileQueuedH5(file) {
        var size = countFileSize(file.size);
        var name = substr_string(file.name);
        var index = filesUpload.length;

        var html = '<tr data-id="' + file.id + '">' +
            '<td>' + index + '</td>' +
            '<td style="text-align:left;padding-left:10px;">' + name + '</td>' +
            '<td>' + size + '</td>' +
            '<td><span class="red" data-file="' + file.name + '">0%</span></td>' +
            '</tr>';

        $('#file_list_h5').append(html);
        fileMap[file.name] = $('[data-file="' + file.name + '"]');
    }

    function handleDragOver(evt) {
        evt.stopPropagation();
        evt.preventDefault();
        if (!isDragOver) {
            $('#drag').addClass('active');
            isDragOver = true;
        }
    }
    
    function handleDragLeave(evt) {
        evt.stopPropagation();
        evt.preventDefault();
        isDragOver = false;
        $('#drag').removeClass('active');
    }

    /**
     * 上传文件
     */
    function uploadFiles(file) {
        isUploading = true;
        currUploadfile = file;

        var fd = new FormData();
        fd.append("fileName", file.name);
        fd.append("fileData", file);

        if (XHR.readyState > 0) {
            XHR = new XMLHttpRequest();
        }

        XHR.upload.addEventListener("progress", progress, false);
        XHR.upload.addEventListener("load", requestLoad, false);
        XHR.upload.addEventListener("error", error, false);
        XHR.upload.addEventListener("abort", abort, false);
        XHR.upload.addEventListener("loadend", loadend, false);
        XHR.upload.addEventListener("loadstart", loadstart, false);

        XHR.open("POST", config.url);
        XHR.send(fd);

        XHR.onreadystatechange = function() {
            if (XHR.readyState === 4) {
                console.log("Upload response:", XHR.status, XHR.responseText);
                
                if (XHR.status === 200) {
                    try {
                        var response = JSON.parse(XHR.responseText);
                        if (response.isSuccess) {
                            uploadSuccess(currUploadfile, response, XHR.status);
                        } else {
                            alert("上传失败: " + (response.errorMsg || "未知错误"));
                            uploadError();
                        }
                    } catch(e) {
                        uploadSuccess(currUploadfile, {}, XHR.status);
                    }
                } else {
                    alert("上传失败，HTTP状态: " + XHR.status);
                    uploadError();
                }

                nextUpload();
            }
        };
    }

    function loadend(evt) {}
    function loadstart(evt) {}
    
    function progress(evt) {
        uploadProgress(currUploadfile, evt.loaded || evt.position, evt.total);
    }
    
    function abort(evt) {}
    
    function error(evt) {
        XHR.abort();
        uploadError();
        nextUpload();
    }
    
    function requestLoad(evt) {}
    
    function nextUpload() {
        isUploading = false;
        if (uploadQueue.length > 0) {
            uploadFiles(uploadQueue.shift());
        } else {
            currUploadfile = {};
        }
    }
    
    function uploadError() {
        removeFileFromFilesUpload(filesUpload, currUploadfile.id);
        var file = currUploadfile;
        if (fileMap[file.name]) {
            fileMap[file.name].removeClass('red').addClass('op_wrong').html('');
        }
    }

    var HTML5Funs = {
        cancelUpload: function(fid) {
            removeFileFromFilesUpload(filesUpload, fid);
            if (currUploadfile.id === fid) {
                XHR.abort();
            } else {
                removeFileFromFilesUpload(uploadQueue, fid);
            }
        }
    };
    
    window.HTML5Funs = HTML5Funs;

})("FormData" in window && "ondrop" in document.body);
