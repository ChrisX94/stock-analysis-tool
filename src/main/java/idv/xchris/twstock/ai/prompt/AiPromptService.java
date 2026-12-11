package idv.xchris.twstock.ai.prompt;

import idv.xchris.twstock.ai.prompt.dto.AiPromptDto;
import idv.xchris.twstock.ai.prompt.dto.AiPromptPreviewRequestDto;
import idv.xchris.twstock.ai.prompt.dto.AiPromptPreviewResponseDto;
import idv.xchris.twstock.ai.prompt.dto.AiPromptSaveRequestDto;

import java.util.List;

public interface AiPromptService {

    /** 分析時使用：目前生效的完整 system prompt（DB → 預設檔，並接上鎖定的輸出格式），有快取 */
    ResolvedPrompt resolve(PromptKey key);

    /** 各 key 目前生效的版本（管理頁用，不走快取） */
    List<AiPromptDto> listActive();

    /** 某 key 的所有歷史版本（新 → 舊） */
    List<AiPromptDto> listVersions(PromptKey key);

    /** 預設檔內容（「還原預設」用） */
    AiPromptDto getDefault(PromptKey key);

    /** 儲存為新版本並立即生效 */
    AiPromptDto save(PromptKey key, AiPromptSaveRequestDto request);

    /** 切換到指定版本（退回舊版） */
    AiPromptDto activate(PromptKey key, int version);

    /** 用草稿 prompt 試跑一次，不儲存 */
    AiPromptPreviewResponseDto preview(PromptKey key, AiPromptPreviewRequestDto request);
}
