/**
 * 公共函数
 */
//全局的配置文件 
var config = {
	fileTypes: ["txt", "epub", "umd"], //允许上传的文件格式
	url: "../addLocalBook",
	fileLimitSize : 500 * 1024 * 1024
};

//文件对应序号
var fileMap = {};

/**
 * HTML5 和 flash 公用，所有文件对象集合
 * @var array
 */
var filesUpload	= [];

//初始化表格
init();

function init(){
	var tr_num = parseInt(Math.round(((window.innerHeight || document.documentElement.clientHeight) *.5)/43));
	var item =  '<tr data-js="item" data-status="init">' +
		'<td><span></span></td>' +
		'<td><span></span></td>' +
		'<td><span></span></td>' +
		'<td><span><i></i></span></td>' +
		'</tr>';
	var i = 0;
	var HTML = '';
	while(i < tr_num){
		HTML = HTML + item;
		i ++;
	}
	$('#drag table tbody').prepend(HTML);
}

//统计文件大小
function countFileSize(fileSize) {
	var KB  = 1024;
	var MB = 1024 * 1024;
	if(KB >= fileSize){
	   return fileSize+"B";
	}else if(MB >= fileSize){
		return (fileSize/KB).toFixed(2)+"KB";
	}else{
		return (fileSize/MB).toFixed(2)+"MB";
	}
}

//如果文件太长进行截取
function substr_string(name) {
	var maxLen = 30;
	var len = name.length;
	if(len < maxLen) return name;

	var lastIndex = name.lastIndexOf(".");
	var suffix = name.substr(lastIndex);
	var pre = name.substr(0, lastIndex);
	var preLen = pre.length;
	var preStart = preLen - 20;
	var fileName = pre.substr(0, 20) + "...." + pre.substr(preStart > 4 ? -4 : -preStart, 4) + suffix;
	return fileName;
}

// 获取文件扩展名
function getFileExtension(filename) {
	if (!filename) return '';
	var lastDot = filename.lastIndexOf('.');
	if (lastDot === -1) return '';
	return filename.substring(lastDot + 1).toLowerCase();
}

function checkFile(file) {
	if (!file.name) {
		return "格式不支持";
	}
	
	var ext = getFileExtension(file.name);
	if (!ext || config.fileTypes.indexOf(ext) === -1) {
		return "格式不支持";
	}

	var len = filesUpload.length;
	for(var i = 0; i < len; i++){
		if(filesUpload[i].name == file.name) {
			return "文件已存在";
		}
	}
	return null;
}

/**
 * 添加文件时，回调的函数
 * @param object file 文件对象
 * @param int type 0 是swf 上传的，1 是html5上传的
 */
function fileQueuedPC(file, type) {
	var size = 0, fid = file.id, name = "";
	type = type || 0;

	if(file != undefined) {
		size = countFileSize(file.size);
		name = substr_string(file.name);

		if ($('#drag tbody tr:last-child').prev().attr('data-status') != 'init') {
			var HTML = '<tr data-js="item" data-status="init">' +
				'<td><span></span></td>' +
				'<td><span></span></td>' +
				'<td><span></span></td>' +
				'<td><span><i></i></span></td>' +
				'</tr>';
			$("#drag tbody tr:last-child").before(HTML);
		}

		var i = $('#drag [data-status=init]').eq(0).index('#drag [data-js=item]');

		$('#drag [data-js=item]').eq(i).children().eq(0).find('span').html(i+1);
		$('#drag [data-js=item]').eq(i).children().eq(1).find('span').html(name);
		$('#drag [data-js=item]').eq(i).children().eq(2).find('span').html(size);
		$('#drag [data-js=item]').eq(i).children().eq(3).find('span i').addClass('red').html('0%');
		$('#drag [data-js=item]').eq(i).attr('data-status', 'ed');

		fileMap[file.name] = $('#drag [data-js=item]').eq(i).children().eq(3).find('span i');
	}
}

//上传时返回的状态
function uploadProgress(file, bytesLoaded, bytesTotal) {
	var percent = parseInt((bytesLoaded/bytesTotal)*100);
	if (fileMap[file.name]) {
		if (fileMap[file.name].hasClass('progress-text')) {
			fileMap[file.name].text(percent + '%');
		} else {
			fileMap[file.name].html(percent + "%");
		}
	}
}

//上传成功
function uploadSuccess(file, serverData, res) {
	if (fileMap[file.name]) {
		fileMap[file.name].removeClass('red uploading').addClass('op_right success').html('');
		// 如果是文本节点，更新为完成
		if (fileMap[file.name].hasClass('progress-text')) {
			fileMap[file.name].text('完成').addClass('success');
		}
	}
}

/**
 * 查找在数组中的位置
 */
function findObjectKey(object, fid) {
	var len = object.length; 
	for(var i = 0; i < len; i++){
		if(object[i].id == fid){
			return i;
		}
	}
	return -1;
}

/**
 * 从全局的文件集合中移除文件，一般上传失败时使用
 */
function removeFileFromFilesUpload(files, fid) {
	var filesUploadKey = findObjectKey(files, fid);
	if(filesUploadKey > -1) {
		files.splice(filesUploadKey, 1);
	}
	return files;
}
